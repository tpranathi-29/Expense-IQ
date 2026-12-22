package com.example.expense_tracker.repository;

import com.example.expense_tracker.model.ExpenseGroup;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ExpenseGroupRepository extends JpaRepository<ExpenseGroup, Long> {
    List<ExpenseGroup> findDistinctByMembersEmailOrderByNameAsc(String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT g FROM ExpenseGroup g WHERE g.id = :id")
    Optional<ExpenseGroup> findByIdForUpdate(@Param("id") Long id);
}
