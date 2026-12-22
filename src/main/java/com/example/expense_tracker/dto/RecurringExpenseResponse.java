package com.example.expense_tracker.dto;

import com.example.expense_tracker.model.RecurrenceFrequency;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringExpenseResponse(
        Long id,
        String title,
        BigDecimal amount,
        String category,
        String description,
        RecurrenceFrequency frequency,
        LocalDate nextRunDate,
        LocalDate endDate,
        boolean active) {
}
