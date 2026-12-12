package com.amber.splitsmart.expense;

import com.amber.splitsmart.balance.AmountByGroup;
import com.amber.splitsmart.balance.AmountByUser;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, Long> {
    @Query("select split from ExpenseSplit split join fetch split.user where split.expense.id in :expenseIds order by split.id")
    List<ExpenseSplit> findAllWithUserByExpenseIds(@Param("expenseIds") List<Long> expenseIds);
    List<ExpenseSplit> findByExpense_IdOrderById(Long expenseId);
    @Query("select split.user.id as userId, sum(split.owedAmount) as amount from ExpenseSplit split where split.expense.group.id = :groupId and split.expense.deletedAt is null group by split.user.id")
    List<AmountByUser> sumOwed(@Param("groupId") Long groupId);
    @Query("select split.expense.group.id as groupId, sum(split.owedAmount) as amount from ExpenseSplit split where split.user.id = :userId and split.expense.deletedAt is null group by split.expense.group.id")
    List<AmountByGroup> sumOwedByGroup(@Param("userId") Long userId);
    void deleteByExpenseId(Long expenseId);
}
