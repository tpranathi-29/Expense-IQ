package com.example.expense_tracker.repository;

import com.example.expense_tracker.dto.CategorySpendProjection;
import com.example.expense_tracker.model.SharedExpense;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface SharedExpenseRepository extends JpaRepository<SharedExpense, Long> {
    @EntityGraph(attributePaths = {"payer", "shares", "shares.user"})
    List<SharedExpense> findByGroupIdOrderByDateDescIdDesc(Long groupId);

    @Query("""
            SELECT e.category AS category, SUM(e.totalAmount) AS totalAmount
            FROM SharedExpense e
            WHERE e.group.id = :groupId
            AND e.date >= :startDate
            AND e.date < :endDate
            GROUP BY e.category
            """)
    List<CategorySpendProjection> getCategorySpending(
            @Param("groupId") Long groupId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
