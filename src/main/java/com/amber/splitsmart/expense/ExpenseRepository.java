package com.amber.splitsmart.expense;

import com.amber.splitsmart.balance.AmountByGroup;
import com.amber.splitsmart.balance.AmountByUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Deleted expenses stay in the table, so every query here must leave them out. */
public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {
    @Override @EntityGraph(attributePaths = "paidBy")
    Page<Expense> findAll(Specification<Expense> filter, Pageable page);
    Optional<Expense> findByIdAndGroup_IdAndDeletedAtIsNull(Long id, Long groupId);
    @Query("select e.paidBy.id as userId, sum(e.totalAmount) as amount from Expense e where e.group.id = :groupId and e.deletedAt is null group by e.paidBy.id")
    List<AmountByUser> sumPaid(@Param("groupId") Long groupId);
    @Query("select e.group.id as groupId, sum(e.totalAmount) as amount from Expense e where e.paidBy.id = :userId and e.deletedAt is null group by e.group.id")
    List<AmountByGroup> sumPaidByGroup(@Param("userId") Long userId);
}
