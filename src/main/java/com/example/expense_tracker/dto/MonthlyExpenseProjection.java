package com.example.expense_tracker.dto;

import java.math.BigDecimal;

public record MonthlyExpenseProjection(
        String month,
        BigDecimal totalAmount) {
}