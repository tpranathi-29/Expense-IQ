package com.example.expense_tracker;

import com.example.expense_tracker.repository.ExpenseRepository;
import com.example.expense_tracker.repository.SharedExpenseRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
class ExpenseTrackerApplicationTests {

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private SharedExpenseRepository sharedExpenseRepository;

    @Test
    void contextLoads() {
    }

    @Test
    void monthlyExpenseAggregationQueryRunsOnConfiguredDatabase() {
        assertTrue(
                expenseRepository.getMonthlyExpenseAggregates(
                        "monthly-query-test@example.invalid")
                        .isEmpty());
    }

    @Test
    void categoryBudgetQueriesRunOnConfiguredDatabase() {
        assertTrue(expenseRepository.getCategorySpending(
                -1L,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 12, 1))
                .isEmpty());
        assertTrue(sharedExpenseRepository.getCategorySpending(
                -1L,
                LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 12, 1))
                .isEmpty());
    }
}
