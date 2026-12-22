package com.example.expense_tracker.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseResponse(
        Long id,
        String title,
        BigDecimal amount,
        String category,
        String type,
        LocalDate date,
        String description,
        String receipt,
        String budgetWarning) {
}
