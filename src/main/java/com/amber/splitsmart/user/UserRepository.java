package com.amber.splitsmart.user;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmail(String email);

    /** The term must already be lower case. */
    @Query("""
        select person from AppUser person
        where (locate(:term, lower(person.name)) > 0 or locate(:term, person.email) > 0)
          and exists (select 1 from ExpenseGroup g join g.members me join g.members other where me.id = :userId and other.id = person.id)
        order by person.name""")
    List<AppUser> searchPeopleInSharedGroups(@Param("userId") Long userId, @Param("term") String term, Limit limit);
}
