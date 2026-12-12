package com.amber.splitsmart.expense;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Search options for a group's expenses; a null option is ignored. Field names match the query parameters. */
public record ExpenseFilter(String q, ExpenseCategory category, Long paidBy, LocalDate from, LocalDate to) {
    Specification<Expense> in(Long groupId) {
        return (root, query, cb) -> {
            Expression<LocalDate> date = date(root, cb);
            // The count query uses this filter too, and must not be sorted.
            if (query.getResultType() == Expense.class) query.orderBy(cb.desc(date), cb.desc(root.get("id")));
            List<Predicate> rules = new ArrayList<>(List.of(cb.equal(root.get("group").get("id"), groupId), cb.isNull(root.get("deletedAt"))));
            if (q != null && !q.isBlank()) {
                String term = q.trim().toLowerCase(Locale.ROOT);
                // LOCATE instead of LIKE, so % and _ are searched for literally.
                rules.add(cb.or(cb.gt(cb.locate(cb.lower(root.get("description")), term), 0), cb.gt(cb.locate(cb.lower(root.get("notes")), term), 0)));
            }
            if (category != null) rules.add(cb.equal(root.get("category"), category));
            if (paidBy != null) rules.add(cb.equal(root.get("paidBy").get("id"), paidBy));
            if (from != null) rules.add(cb.greaterThanOrEqualTo(date, from));
            if (to != null) rules.add(cb.lessThanOrEqualTo(date, to));
            return cb.and(rules.toArray(Predicate[]::new));
        };
    }
    /** Local databases created before expenses had dates fall back to the day the expense was added. */
    private static Expression<LocalDate> date(Root<Expense> root, CriteriaBuilder cb) {
        return cb.coalesce(root.<LocalDate>get("expenseDate"), root.get("createdAt").as(LocalDate.class));
    }
}
