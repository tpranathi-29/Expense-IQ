package com.example.expense_tracker.service;

public record GroupMemberAddedEvent(
        String recipientEmail,
        String recipientName,
        String groupName,
        String addedByName) {
}
