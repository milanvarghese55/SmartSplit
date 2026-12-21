package com.smartsplit.repo;

import com.smartsplit.domain.Expense;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    @Query("""
            SELECT DISTINCT e FROM Expense e
            LEFT JOIN FETCH e.splits
            WHERE e.groupId = :groupId
            ORDER BY e.expenseDate DESC, e.id DESC
            """)
    List<Expense> findByGroupIdWithSplits(@Param("groupId") Long groupId);

    @Query("""
            SELECT e FROM Expense e
            LEFT JOIN FETCH e.splits
            WHERE e.id = :id AND e.groupId = :groupId
            """)
    Optional<Expense> findByIdAndGroupIdWithSplits(@Param("id") Long id, @Param("groupId") Long groupId);

    List<Expense> findByGroupId(Long groupId);
}
