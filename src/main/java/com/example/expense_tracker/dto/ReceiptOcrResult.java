package com.example.expense_tracker.dto;

import java.math.BigDecimal;

public record ReceiptOcrResult(
        String fileName,
        String merchant,
        BigDecimal amount,
        String rawText,
        String message) {
}