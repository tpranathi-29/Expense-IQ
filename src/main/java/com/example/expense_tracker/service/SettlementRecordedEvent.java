package com.example.expense_tracker.service;

import java.math.BigDecimal;

public record SettlementRecordedEvent(
        String groupName,
        String payerName,
        String payerEmail,
        String recipientName,
        String recipientEmail,
        BigDecimal amount) {
}
