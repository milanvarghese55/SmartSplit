package com.smartsplit.repo;

import com.smartsplit.domain.ExpenseSplit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ExpenseSplitRepository extends JpaRepository<ExpenseSplit, Long> {

    @Query("""
            SELECT s FROM ExpenseSplit s
            JOIN s.expense e
            WHERE e.groupId = :groupId
            """)
    List<ExpenseSplit> findByGroupId(@Param("groupId") Long groupId);
}
