package com.amber.splitsmart.expense;

import com.amber.splitsmart.balance.AmountByUser;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, Long> {
    @Query("select split from ExpenseSplit split join fetch split.user join fetch split.expense e where e.group.id = :groupId and e.deletedAt is null order by split.id")
    List<ExpenseSplit> findAllWithUserByGroupId(@Param("groupId") Long groupId);
    List<ExpenseSplit> findByExpense_IdOrderById(Long expenseId);
    @Query("select split.user.id as userId, sum(split.owedAmount) as amount from ExpenseSplit split where split.expense.group.id = :groupId and split.expense.deletedAt is null group by split.user.id")
    List<AmountByUser> sumOwed(@Param("groupId") Long groupId);
    void deleteByExpenseId(Long expenseId);
}
