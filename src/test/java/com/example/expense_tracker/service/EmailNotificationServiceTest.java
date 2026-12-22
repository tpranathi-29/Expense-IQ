package com.example.expense_tracker.service;

import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class EmailNotificationServiceTest {

    @Test
    void notifiesBothParticipantsWhenSettlementIsRecorded() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        EmailNotificationService service =
                new EmailNotificationService(mailSender, "ledger@example.com");

        service.onSettlementRecorded(new SettlementRecordedEvent(
                "Trip",
                "Alice",
                "alice@example.com",
                "Bob",
                "bob@example.com",
                new BigDecimal("12.50")));

        verify(mailSender, times(2)).send(any(SimpleMailMessage.class));
    }

    @Test
    void notifiesTheMemberWhoWasAddedToAGroup() {
        JavaMailSender mailSender = mock(JavaMailSender.class);
        EmailNotificationService service =
                new EmailNotificationService(mailSender, "ledger@example.com");

        service.onGroupMemberAdded(new GroupMemberAddedEvent(
                "bob@example.com", "Bob", "Trip", "Alice"));

        org.mockito.ArgumentCaptor<SimpleMailMessage> message =
                org.mockito.ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertEquals("bob@example.com", message.getValue().getTo()[0]);
    }
}
