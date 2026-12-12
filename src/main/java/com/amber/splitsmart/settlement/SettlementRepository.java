package com.amber.splitsmart.settlement;

import com.amber.splitsmart.balance.AmountByGroup;
import com.amber.splitsmart.balance.AmountByUser;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SettlementRepository extends JpaRepository<Settlement, Long> {
    @EntityGraph(attributePaths = {"payer", "payee"})
    List<Settlement> findByGroup_IdAndStatusInOrderByIdDesc(Long groupId, List<SettlementStatus> statuses);
    Optional<Settlement> findByIdAndGroup_Id(Long id, Long groupId);
    boolean existsByGroup_IdAndStatus(Long groupId, SettlementStatus status);

    @Query("select s.payer.id as userId, sum(s.amount) as amount from Settlement s where s.group.id = :groupId and s.status = :status group by s.payer.id")
    List<AmountByUser> sumPaid(@Param("groupId") Long groupId, @Param("status") SettlementStatus status);
    @Query("select s.payee.id as userId, sum(s.amount) as amount from Settlement s where s.group.id = :groupId and s.status = :status group by s.payee.id")
    List<AmountByUser> sumReceived(@Param("groupId") Long groupId, @Param("status") SettlementStatus status);

    @Query("select s.group.id as groupId, sum(s.amount) as amount from Settlement s where s.payer.id = :userId and s.status = :status group by s.group.id")
    List<AmountByGroup> sumPaidByGroup(@Param("userId") Long userId, @Param("status") SettlementStatus status);
    @Query("select s.group.id as groupId, sum(s.amount) as amount from Settlement s where s.payee.id = :userId and s.status = :status group by s.group.id")
    List<AmountByGroup> sumReceivedByGroup(@Param("userId") Long userId, @Param("status") SettlementStatus status);

    @Query("select count(s) > 0 from Settlement s where s.group.id = :groupId and s.status = :status and (s.payer.id = :userId or s.payee.id = :userId)")
    boolean existsForUser(@Param("groupId") Long groupId, @Param("userId") Long userId, @Param("status") SettlementStatus status);
}
