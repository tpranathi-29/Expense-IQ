package com.example.expense_tracker.repository;

import com.example.expense_tracker.model.MonthlyBudget;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MonthlyBudgetRepository
        extends JpaRepository<MonthlyBudget, Long> {

    List<MonthlyBudget> findByUser_IdOrderByCategoryAsc(Long userId);

    Optional<MonthlyBudget> findByUser_IdAndCategoryIgnoreCase(
            Long userId,
            String category);

    List<MonthlyBudget> findByGroup_IdOrderByCategoryAsc(Long groupId);

    Optional<MonthlyBudget> findByGroup_IdAndCategoryIgnoreCase(
            Long groupId,
            String category);

    Optional<MonthlyBudget> findByIdAndUser_Id(Long id, Long userId);

    Optional<MonthlyBudget> findByIdAndGroup_Id(Long id, Long groupId);
}
