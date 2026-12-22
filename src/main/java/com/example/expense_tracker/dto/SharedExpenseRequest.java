package com.example.expense_tracker.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SharedExpenseRequest(
        @NotBlank String description,
        @NotNull @Positive BigDecimal totalAmount,
        @NotNull LocalDate date,
        @NotBlank String payerEmail,
        @NotEmpty List<@Valid ShareRequest> shares,
        String category,
        SplitType splitType) {

    public SharedExpenseRequest(
            String description,
            BigDecimal totalAmount,
            LocalDate date,
            String payerEmail,
            List<ShareRequest> shares,
            String category) {
        this(description, totalAmount, date, payerEmail, shares, category, SplitType.AMOUNT);
    }

    public enum SplitType {
        AMOUNT,
        PERCENTAGE
    }

    public record ShareRequest(
            @NotBlank String userEmail,
            @Positive BigDecimal amount,
            @Positive BigDecimal percentage) {

        public ShareRequest(String userEmail, BigDecimal amount) {
            this(userEmail, amount, null);
        }
    }
}
