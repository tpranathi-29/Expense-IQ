package com.example.expense_tracker.service;

import com.example.expense_tracker.dto.CategorySpendProjection;
import com.example.expense_tracker.model.MonthlyBudget;
import com.example.expense_tracker.repository.ExpenseGroupRepository;
import com.example.expense_tracker.repository.ExpenseRepository;
import com.example.expense_tracker.repository.MonthlyBudgetRepository;
import com.example.expense_tracker.repository.SharedExpenseRepository;
import com.example.expense_tracker.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BudgetServiceTest {

    @Mock
    private MonthlyBudgetRepository budgetRepository;

    @Mock
    private ExpenseRepository expenseRepository;

    @Mock
    private SharedExpenseRepository sharedExpenseRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ExpenseGroupRepository groupRepository;

    @InjectMocks
    private BudgetService budgetService;

    @Test
    void warnsWhenPersonalCategorySpendingExceedsMonthlyBudget() {
        MonthlyBudget budget = new MonthlyBudget();
        budget.setAmount(new BigDecimal("100.00"));
        when(budgetRepository.findByUser_IdAndCategoryIgnoreCase(7L, "Food"))
                .thenReturn(Optional.of(budget));

        CategorySpendProjection spending = org.mockito.Mockito.mock(
                CategorySpendProjection.class);
        when(spending.getCategory()).thenReturn("Food");
        when(spending.getTotalAmount()).thenReturn(new BigDecimal("125.00"));
        when(expenseRepository.getCategorySpending(
                eq(7L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(spending));

        String warning = budgetService.personalBudgetWarning(
                7L,
                "Food",
                LocalDate.of(2026, 11, 26));

        assertEquals(
                "Monthly budget exceeded for Food in 2026-11.",
                warning);
    }
}
