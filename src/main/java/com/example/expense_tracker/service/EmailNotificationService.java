package com.example.expense_tracker.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Locale;

@Service
@ConditionalOnProperty(name = "app.notifications.email-enabled", havingValue = "true")
public class EmailNotificationService {

    private static final Logger logger =
            LoggerFactory.getLogger(EmailNotificationService.class);

    private final JavaMailSender mailSender;
    private final String fromAddress;

    public EmailNotificationService(
            JavaMailSender mailSender,
            @Value("${app.notifications.from}") String fromAddress) {
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onGroupMemberAdded(GroupMemberAddedEvent event) {
        send(
                event.recipientEmail(),
                "You've been added to " + event.groupName(),
                "Hi " + event.recipientName() + ",\n\n"
                        + event.addedByName() + " added you to the group \""
                        + event.groupName() + "\".");
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSettlementRecorded(SettlementRecordedEvent event) {
        String subject = "Settlement recorded for " + event.groupName();
        String details = event.payerName() + " paid "
                + String.format(Locale.ROOT, "%.2f", event.amount())
                + " to " + event.recipientName() + " in the group \""
                + event.groupName() + "\".";

        send(event.recipientEmail(), subject, details);
        if (!event.payerEmail().equalsIgnoreCase(event.recipientEmail())) {
            send(event.payerEmail(), subject, details);
        }
    }

    private void send(String recipient, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromAddress);
        message.setTo(recipient);
        message.setSubject(subject);
        message.setText(body);
        try {
            mailSender.send(message);
        } catch (MailException exception) {
            logger.error("Could not send an email notification", exception);
        }
    }
}
