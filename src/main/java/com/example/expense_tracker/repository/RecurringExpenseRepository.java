package com.example.expense_tracker.repository;

import com.example.expense_tracker.model.RecurringExpense;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface RecurringExpenseRepository
        extends JpaRepository<RecurringExpense, Long> {

    List<RecurringExpense> findByUser_IdOrderByNextRunDateAsc(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT recurring
            FROM RecurringExpense recurring
            WHERE recurring.active = true
            AND recurring.nextRunDate <= :today
            """)
    List<RecurringExpense> findDueForUpdate(@Param("today") LocalDate today);
}
