package com.amber.splitsmart.group;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupRepository extends JpaRepository<ExpenseGroup, Long> {
    @EntityGraph(attributePaths = "members")
    Optional<ExpenseGroup> findWithMembersById(Long id);
    boolean existsByIdAndMembers_Id(Long id, Long userId);
    boolean existsByIdAndArchivedTrue(Long id);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select g from ExpenseGroup g where g.id = :id")
    Optional<ExpenseGroup> findLockedById(@Param("id") Long id);
    /** Loads every member of each group, not only the matching one. */
    @Query("select distinct g from ExpenseGroup g left join fetch g.members where g.id in (select mine.id from ExpenseGroup mine join mine.members me where me.id = :userId) order by g.id desc")
    List<ExpenseGroup> findAllForMember(@Param("userId") Long userId);
}
