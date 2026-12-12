package com.amber.splitsmart.settlement;

import com.amber.splitsmart.balance.AmountByUser;
import com.amber.splitsmart.balance.BalanceService;
import com.amber.splitsmart.group.ExpenseGroup;
import com.amber.splitsmart.group.GroupService;
import com.amber.splitsmart.user.AppUser;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettlementService {
    private final SettlementRepository settlements; private final GroupService groups; private final BalanceService balances;
    SettlementService(SettlementRepository settlements, GroupService groups, BalanceService balances) { this.settlements = settlements; this.groups = groups; this.balances = balances; }

    @Transactional(readOnly = true)
    public List<Settlement> list(Long groupId) {
        return settlements.findByGroup_IdAndStatusInOrderByIdDesc(groupId, List.of(SettlementStatus.PENDING, SettlementStatus.CONFIRMED));
    }

    /** The payee's own record counts at once; the payer's waits for the payee, who would lose out if it were wrong. */
    @Transactional
    public Settlement record(Long groupId, AppUser actor, Long payerId, Long payeeId, BigDecimal amount) {
        if (amount.signum() <= 0) throw new IllegalArgumentException("Amount must be greater than zero");
        if (amount.stripTrailingZeros().scale() > 2) throw new IllegalArgumentException("Amount can have at most 2 decimal places");
        if (payerId.equals(payeeId)) throw new IllegalArgumentException("Choose two different people");
        boolean byPayee = actor.getId().equals(payeeId);
        if (!byPayee && !actor.getId().equals(payerId)) throw new IllegalArgumentException("You can only record payments you made or received");
        ExpenseGroup group = groups.lock(groupId);
        AppUser payer = groups.member(group, payerId), payee = groups.member(group, payeeId);

        var net = balances.netBalances(groupId);
        BigDecimal stillOwed = net.get(payerId).negate().subtract(amountOf(settlements.sumPaid(groupId, SettlementStatus.PENDING), payerId));
        BigDecimal stillDue = net.get(payeeId).subtract(amountOf(settlements.sumReceived(groupId, SettlementStatus.PENDING), payeeId));
        BigDecimal limit = stillOwed.min(stillDue);
        if (limit.signum() <= 0) throw new IllegalStateException("There is nothing left to pay here. Check for payments waiting to be confirmed.");
        if (amount.compareTo(limit) > 0) throw new IllegalStateException("That is more than is owed. The most you can record is " + limit.toPlainString() + ".");
        return settlements.save(new Settlement(group, payer, payee, amount.setScale(2, RoundingMode.UNNECESSARY), byPayee ? SettlementStatus.CONFIRMED : SettlementStatus.PENDING));
    }

    @Transactional
    public void confirm(Long groupId, Long settlementId, AppUser actor) {
        Settlement settlement = find(groupId, settlementId);
        requirePayee(settlement, actor);
        requirePending(settlement);
        settlement.resolve(SettlementStatus.CONFIRMED);
    }

    /** Also undoes a payment the payee confirmed by mistake. */
    @Transactional
    public void decline(Long groupId, Long settlementId, AppUser actor) {
        Settlement settlement = find(groupId, settlementId);
        requirePayee(settlement, actor);
        if (settlement.getStatus() != SettlementStatus.CONFIRMED) requirePending(settlement);
        if (!settlement.getGroup().hasMember(settlement.getPayer().getId())) throw new IllegalStateException(settlement.getPayer().getName() + " has left the group, so this payment can't be changed");
        settlement.resolve(SettlementStatus.DECLINED);
    }

    @Transactional
    public void cancel(Long groupId, Long settlementId, AppUser actor) {
        Settlement settlement = find(groupId, settlementId);
        if (!settlement.getPayer().getId().equals(actor.getId())) throw new IllegalArgumentException("Only the person who paid can cancel this");
        requirePending(settlement);
        settlement.resolve(SettlementStatus.CANCELLED);
    }

    private Settlement find(Long groupId, Long settlementId) {
        groups.lock(groupId);
        return settlements.findByIdAndGroup_Id(settlementId, groupId).orElseThrow(() -> new IllegalArgumentException("Payment not found"));
    }
    private static void requirePayee(Settlement settlement, AppUser actor) {
        if (!settlement.getPayee().getId().equals(actor.getId())) throw new IllegalArgumentException("Only the person who was paid can do this");
    }
    private static void requirePending(Settlement settlement) {
        if (settlement.getStatus() != SettlementStatus.PENDING) throw new IllegalStateException("This payment is no longer waiting for confirmation");
    }
    private static BigDecimal amountOf(List<AmountByUser> amounts, Long userId) {
        return amounts.stream().filter(item -> item.getUserId().equals(userId)).map(AmountByUser::getAmount).findFirst().orElse(BigDecimal.ZERO);
    }
}
