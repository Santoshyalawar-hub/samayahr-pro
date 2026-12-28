package com.samayahr.event;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Versioned, PII-free contract for dispatching one persisted reminder communication. */
public record SubscriptionReminderRequestedEvent(
        UUID eventId,
        String eventType,
        int schemaVersion,
        Instant occurredAt,
        String tenantCode,
        Long companyId,
        Long communicationId,
        LocalDate expiryDate,
        int daysBeforeExpiry,
        String idempotencyKey) {

    public static final String TYPE = "samayahr.subscription.reminder.requested.v1";
    public static final int VERSION = 1;
}
