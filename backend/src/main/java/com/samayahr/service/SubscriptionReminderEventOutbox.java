package com.samayahr.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.samayahr.entity.Company;
import com.samayahr.entity.EmailCommunication;
import com.samayahr.event.SubscriptionReminderRequestedEvent;
import com.samayahr.repository.SubscriptionReminderOutboxRepository;

@Service
public class SubscriptionReminderEventOutbox {
    private final SaasEmailCommunicationService communications;
    private final SubscriptionReminderOutboxRepository outbox;
    private final ObjectMapper mapper;

    public SubscriptionReminderEventOutbox(SaasEmailCommunicationService communications,
            SubscriptionReminderOutboxRepository outbox, ObjectMapper mapper) {
        this.communications = communications;
        this.outbox = outbox;
        this.mapper = mapper;
    }

    @Transactional
    public boolean queue(Company company, Long days, String recipientEmail, String subject,
                         String idempotencyKey) {
        String emailType = "SUBSCRIPTION_REMINDER_" + days;
        EmailCommunication record = communications.queueOnce(emailType, idempotencyKey, company,
                null, recipientEmail, subject, "SUBSCRIPTION_EXPIRY").orElse(null);
        if (record == null) return false;

        SubscriptionReminderRequestedEvent event = new SubscriptionReminderRequestedEvent(
                UUID.randomUUID(), SubscriptionReminderRequestedEvent.TYPE,
                SubscriptionReminderRequestedEvent.VERSION, Instant.now(), company.getTenantCode(),
                company.getId(), record.getId(), company.getExpiryDate(), days.intValue(),
                idempotencyKey);
        try {
            outbox.enqueue(event, mapper.writeValueAsString(event));
            return true;
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Unable to serialize subscription reminder event", error);
        }
    }
}
