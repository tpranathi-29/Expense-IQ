package com.example.expense_tracker.dto;

import java.math.BigDecimal;

public record BudgetStatusResponse(
        Long id,
        String category,
        String month,
        BigDecimal budgetAmount,
        BigDecimal spent,
        BigDecimal remaining,
        boolean overBudget,
        String warning) {
}
