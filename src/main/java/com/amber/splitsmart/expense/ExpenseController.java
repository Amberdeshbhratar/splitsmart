package com.amber.splitsmart.expense;

import com.amber.splitsmart.user.AppUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/groups/{groupId}/expenses")
public class ExpenseController {
    private final ExpenseService service;
    ExpenseController(ExpenseService service) { this.service = service; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    ExpenseId create(@PathVariable Long groupId, @Valid @RequestBody ExpenseRequest request) { return new ExpenseId(service.create(groupId, request).getId()); }
    @PutMapping("/{expenseId}")
    ExpenseId update(@PathVariable Long groupId, @PathVariable Long expenseId, @Valid @RequestBody ExpenseRequest request) { return new ExpenseId(service.update(groupId, expenseId, request).getId()); }
    @DeleteMapping("/{expenseId}") @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long groupId, @PathVariable Long expenseId, @RequestAttribute("currentUser") AppUser user) { service.delete(groupId, expenseId, user); }
    @GetMapping
    ExpensePage search(@PathVariable Long groupId, ExpenseFilter filter, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) { return service.search(groupId, filter, page, size); }
    @GetMapping("/{expenseId}")
    ExpenseSummary get(@PathVariable Long groupId, @PathVariable Long expenseId) { return service.get(groupId, expenseId); }

    record ExpenseId(Long id) { }
    record ExpensePage(List<ExpenseSummary> items, long total, boolean hasMore) { }
    record ExpenseRequest(@NotBlank(message = "Enter a description") @Size(max = 255, message = "Description is too long") String description,
                          @NotNull(message = "Enter an amount") BigDecimal totalAmount, @NotNull(message = "Choose who paid") Long paidByUserId,
                          @NotEmpty(message = "Choose at least one person to split with") List<String> participantEmails, SplitType splitType, Map<String, BigDecimal> allocations,
                          LocalDate expenseDate, ExpenseCategory category, @Size(max = 1000, message = "Notes can have at most 1000 characters") String notes) { }
    /** locked means someone in it has left the group, so it can no longer change. */
    record ExpenseSummary(Long id, String description, BigDecimal totalAmount, Long paidByUserId, String paidByName, String paidByEmail, Instant createdAt, LocalDate expenseDate, ExpenseCategory category, String notes, boolean locked, SplitType splitType, List<SplitSummary> splits) { }
    /** allocation is the value to show in the edit form; owedAmount is what the person actually owes. */
    record SplitSummary(Long userId, String name, String email, BigDecimal owedAmount, BigDecimal allocation) { }
}
