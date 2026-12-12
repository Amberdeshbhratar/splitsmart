package com.amber.splitsmart.expense;

import com.amber.splitsmart.expense.ExpenseController.ExpensePage;
import com.amber.splitsmart.expense.ExpenseController.ExpenseRequest;
import com.amber.splitsmart.expense.ExpenseController.ExpenseSummary;
import com.amber.splitsmart.expense.ExpenseController.SplitSummary;
import com.amber.splitsmart.group.ExpenseGroup;
import com.amber.splitsmart.group.GroupRepository;
import com.amber.splitsmart.group.GroupService;
import com.amber.splitsmart.user.AppUser;
import com.amber.splitsmart.user.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExpenseService {
    private final GroupService groupService; private final GroupRepository groups; private final UserRepository users; private final ExpenseRepository expenses; private final ExpenseSplitRepository splits;
    ExpenseService(GroupService groupService, GroupRepository groups, UserRepository users, ExpenseRepository expenses, ExpenseSplitRepository splits) {
        this.groupService = groupService; this.groups = groups; this.users = users; this.expenses = expenses; this.splits = splits;
    }

    @Transactional
    public Expense create(Long groupId, ExpenseRequest request) {
        ExpenseGroup group = groupService.lock(groupId);
        return save(group, new Expense(group), request);
    }
    @Transactional
    public Expense update(Long groupId, Long expenseId, ExpenseRequest request) {
        ExpenseGroup group = groupService.lock(groupId);
        return save(group, findEditable(group, expenseId), request);
    }
    /** Only hides the expense, so a disputed one can still be recovered from the database. */
    @Transactional
    public void delete(Long groupId, Long expenseId, AppUser user) {
        findEditable(groupService.lock(groupId), expenseId).delete(user);
    }

    private Expense findEditable(ExpenseGroup group, Long expenseId) {
        Expense expense = expenses.findByIdAndGroup_IdAndDeletedAtIsNull(expenseId, group.getId()).orElseThrow(() -> new IllegalArgumentException("Expense not found"));
        if (isLocked(group, expense, splits.findByExpense_IdOrderById(expenseId))) throw new IllegalStateException("Someone in this expense has left the group, so it can't be changed");
        return expense;
    }
    /** People can only leave with a zero balance; changing their old expenses afterwards would give them a debt nobody can settle. */
    private static boolean isLocked(ExpenseGroup group, Expense expense, List<ExpenseSplit> expenseSplits) {
        return !group.hasMember(expense.getPaidBy().getId()) || expenseSplits.stream().anyMatch(split -> !group.hasMember(split.getUser().getId()));
    }

    private Expense save(ExpenseGroup group, Expense expense, ExpenseRequest request) {
        BigDecimal total = request.totalAmount();
        if (total.signum() <= 0) throw new IllegalArgumentException("Amount must be greater than zero");
        if (hasMoreThanTwoDecimals(total)) throw new IllegalArgumentException("Amount can have at most 2 decimal places");
        LocalDate today = LocalDate.now(Expense.ZONE), date = request.expenseDate() == null ? today : request.expenseDate();
        // One day of slack for people travelling in time zones ahead of India.
        if (date.isAfter(today.plusDays(1))) throw new IllegalArgumentException("The date can't be in the future");
        AppUser payer = groupService.member(group, request.paidByUserId());
        List<AppUser> participants = request.participantEmails().stream().map(email -> email.trim().toLowerCase(Locale.ROOT)).distinct().map(email -> users.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("Participant not found: " + email))).toList();
        if (participants.stream().anyMatch(user -> !group.hasMember(user.getId()))) throw new IllegalArgumentException("Every participant must belong to the group");
        SplitType type = request.splitType() == null ? SplitType.EQUAL : request.splitType();
        Map<String, BigDecimal> inputs = request.allocations() == null ? Map.of() : request.allocations();
        List<BigDecimal> amounts = calculateAmounts(total, participants, type, inputs);
        String notes = request.notes() == null || request.notes().isBlank() ? null : request.notes().trim();

        if (expense.getId() != null) splits.deleteByExpenseId(expense.getId());
        expense.revise(payer, request.description().trim(), total.setScale(2, RoundingMode.UNNECESSARY), type, date, request.category() == null ? ExpenseCategory.OTHER : request.category(), notes);
        Expense saved = expenses.save(expense);
        List<ExpenseSplit> expenseSplits = new ArrayList<>();
        for (int index = 0; index < participants.size(); index++) {
            AppUser participant = participants.get(index);
            BigDecimal allocation = type == SplitType.EQUAL ? null : inputs.getOrDefault(participant.getEmail(), BigDecimal.ZERO);
            expenseSplits.add(new ExpenseSplit(saved, participant, amounts.get(index), allocation));
        }
        splits.saveAll(expenseSplits);
        return saved;
    }
    private List<BigDecimal> calculateAmounts(BigDecimal total, List<AppUser> people, SplitType type, Map<String, BigDecimal> raw) {
        List<BigDecimal> values = people.stream().map(p -> raw.getOrDefault(p.getEmail(), BigDecimal.ZERO)).toList();
        if (type != SplitType.EQUAL && values.stream().anyMatch(this::hasMoreThanTwoDecimals)) throw new IllegalArgumentException("Split values can have at most 2 decimal places");
        if (type == SplitType.EXACT) {
            if (values.stream().reduce(BigDecimal.ZERO, BigDecimal::add).compareTo(total) != 0) throw new IllegalArgumentException("Exact amounts must add up to the total");
            if (values.stream().anyMatch(v -> v.signum() < 0)) throw new IllegalArgumentException("Split amounts cannot be negative");
            return values;
        }
        if (type == SplitType.ADJUSTMENT) {
            BigDecimal base = total.subtract(values.stream().reduce(BigDecimal.ZERO, BigDecimal::add)).divide(BigDecimal.valueOf(people.size()), 2, RoundingMode.DOWN);
            List<BigDecimal> result = new ArrayList<>();
            for (BigDecimal adjustment : values) { BigDecimal amount = base.add(adjustment); if (amount.signum() < 0) throw new IllegalArgumentException("An adjustment makes a share negative"); result.add(amount); }
            return distributeRemainder(total, result);
        }
        if (type == SplitType.SHARES) {
            if (values.stream().anyMatch(v -> v.signum() <= 0)) throw new IllegalArgumentException("Each person needs at least one share");
            BigDecimal units = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
            return distributeRemainder(total, values.stream().map(v -> total.multiply(v).divide(units, 2, RoundingMode.DOWN)).toList());
        }
        BigDecimal each = total.divide(BigDecimal.valueOf(people.size()), 2, RoundingMode.DOWN);
        return distributeRemainder(total, java.util.Collections.nCopies(people.size(), each));
    }

    private boolean hasMoreThanTwoDecimals(BigDecimal value) { return value.stripTrailingZeros().scale() > 2; }
    private List<BigDecimal> distributeRemainder(BigDecimal total, List<BigDecimal> preliminary) {
        List<BigDecimal> result = new ArrayList<>(preliminary);
        BigDecimal remainder = total.subtract(result.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        result.set(0, result.get(0).add(remainder));
        return result;
    }


    /** Newest first. */
    @Transactional(readOnly = true)
    public ExpensePage search(Long groupId, ExpenseFilter filter, int page, int size) {
        ExpenseGroup group = groups.findWithMembersById(groupId).orElseThrow(() -> new IllegalArgumentException("Group not found"));
        var found = expenses.findAll(filter.in(groupId), PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100)));
        var splitsByExpense = splits.findAllWithUserByExpenseIds(found.map(Expense::getId).toList()).stream().collect(Collectors.groupingBy(split -> split.getExpense().getId()));
        return new ExpensePage(found.map(expense -> summarize(group, expense, splitsByExpense.getOrDefault(expense.getId(), List.of()))).toList(), found.getTotalElements(), found.hasNext());
    }
    @Transactional(readOnly = true)
    public ExpenseSummary get(Long groupId, Long expenseId) {
        ExpenseGroup group = groups.findWithMembersById(groupId).orElseThrow(() -> new IllegalArgumentException("Group not found"));
        Expense expense = expenses.findByIdAndGroup_IdAndDeletedAtIsNull(expenseId, groupId).orElseThrow(() -> new IllegalArgumentException("Expense not found"));
        return summarize(group, expense, splits.findByExpense_IdOrderById(expenseId));
    }
    private static ExpenseSummary summarize(ExpenseGroup group, Expense expense, List<ExpenseSplit> expenseSplits) {
        // Older expenses did not store a split type. Their exact amounts are known, so reopening them as EXACT keeps every share unchanged.
        boolean legacy = expense.getSplitType() == null;
        var people = expenseSplits.stream().map(split -> new SplitSummary(split.getUser().getId(), split.getUser().getName(), split.getUser().getEmail(), split.getOwedAmount(), legacy ? split.getOwedAmount() : split.getAllocation())).toList();
        AppUser payer = expense.getPaidBy();
        return new ExpenseSummary(expense.getId(), expense.getDescription(), expense.getTotalAmount(), payer.getId(), payer.getName(), payer.getEmail(), expense.getCreatedAt(), expense.getExpenseDate(), expense.getCategory(), expense.getNotes(), isLocked(group, expense, expenseSplits), legacy ? SplitType.EXACT : expense.getSplitType(), people);
    }
}
