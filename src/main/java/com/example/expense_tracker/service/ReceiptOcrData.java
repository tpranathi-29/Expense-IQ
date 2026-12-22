package com.example.expense_tracker.service;

import java.math.BigDecimal;

public record ReceiptOcrData(
        String rawText,
        String merchant,
        BigDecimal amount,
        String message
) {
}
