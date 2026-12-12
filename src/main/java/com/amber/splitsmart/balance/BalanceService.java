package com.amber.splitsmart.balance;

import com.amber.splitsmart.expense.ExpenseRepository;
import com.amber.splitsmart.expense.ExpenseSplitRepository;
import com.amber.splitsmart.group.ExpenseGroup;
import com.amber.splitsmart.group.GroupRepository;
import com.amber.splitsmart.settlement.SettlementRepository;
import com.amber.splitsmart.settlement.SettlementStatus;
import com.amber.splitsmart.user.AppUser;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BalanceService {
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2);
    private final GroupRepository groups; private final ExpenseRepository expenses; private final ExpenseSplitRepository splits; private final SettlementRepository settlements;
    BalanceService(GroupRepository groups, ExpenseRepository expenses, ExpenseSplitRepository splits, SettlementRepository settlements) {
        this.groups = groups; this.expenses = expenses; this.splits = splits; this.settlements = settlements;
    }

    /** Positive means the person should receive money. People who left are at zero and are not listed. */
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> netBalances(Long groupId) {
        ExpenseGroup group = groups.findWithMembersById(groupId).orElseThrow(() -> new IllegalArgumentException("Group not found"));
        Map<Long, BigDecimal> net = new LinkedHashMap<>();
        for (AmountByUser paid : expenses.sumPaid(groupId)) net.merge(paid.getUserId(), paid.getAmount(), BigDecimal::add);
        for (AmountByUser owed : splits.sumOwed(groupId)) net.merge(owed.getUserId(), owed.getAmount().negate(), BigDecimal::add);
        for (AmountByUser paid : settlements.sumPaid(groupId, SettlementStatus.CONFIRMED)) net.merge(paid.getUserId(), paid.getAmount(), BigDecimal::add);
        for (AmountByUser received : settlements.sumReceived(groupId, SettlementStatus.CONFIRMED)) net.merge(received.getUserId(), received.getAmount().negate(), BigDecimal::add);
        net.values().removeIf(amount -> amount.signum() == 0);
        for (AppUser member : group.getMembers()) net.putIfAbsent(member.getId(), ZERO);
        return net;
    }

    /** One person's net balance per group; groups where they are settled are left out. */
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> balancesOf(Long userId) {
        Map<Long, BigDecimal> net = new LinkedHashMap<>();
        for (AmountByGroup paid : expenses.sumPaidByGroup(userId)) net.merge(paid.getGroupId(), paid.getAmount(), BigDecimal::add);
        for (AmountByGroup owed : splits.sumOwedByGroup(userId)) net.merge(owed.getGroupId(), owed.getAmount().negate(), BigDecimal::add);
        for (AmountByGroup paid : settlements.sumPaidByGroup(userId, SettlementStatus.CONFIRMED)) net.merge(paid.getGroupId(), paid.getAmount(), BigDecimal::add);
        for (AmountByGroup received : settlements.sumReceivedByGroup(userId, SettlementStatus.CONFIRMED)) net.merge(received.getGroupId(), received.getAmount().negate(), BigDecimal::add);
        net.values().removeIf(amount -> amount.signum() == 0);
        return net;
    }
}
