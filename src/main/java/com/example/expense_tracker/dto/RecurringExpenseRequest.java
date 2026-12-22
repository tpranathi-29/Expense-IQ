package com.example.expense_tracker.dto;

import com.example.expense_tracker.model.RecurrenceFrequency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringExpenseRequest(
        @NotBlank String title,
        @NotNull @Positive BigDecimal amount,
        @NotBlank String category,
        @NotBlank String description,
        @NotNull RecurrenceFrequency frequency,
        @NotNull LocalDate nextRunDate,
        LocalDate endDate) {
}
