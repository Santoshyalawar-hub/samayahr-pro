package com.samayahr.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import com.samayahr.event.SubscriptionReminderRequestedEvent;

@Repository
public class SubscriptionReminderOutboxRepository {
    private final JdbcTemplate jdbc;

    public SubscriptionReminderOutboxRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void enqueue(SubscriptionReminderRequestedEvent event, String payload) {
        jdbc.update("""
                INSERT INTO subscription_reminder_event_outbox
                    (event_id, event_type, communication_id, tenant_code, company_id, payload)
                VALUES (?, ?, ?, ?, ?, CAST(? AS JSON))
                """, event.eventId().toString(), event.eventType(), event.communicationId(),
                event.tenantCode(), event.companyId(), payload);
    }

    public List<OutboxMessage> findDue(LocalDateTime now, int limit) {
        return jdbc.query("""
                SELECT event_id, payload, publish_attempts
                FROM subscription_reminder_event_outbox
                WHERE status = 'PENDING' AND next_attempt_at <= ?
                ORDER BY created_at ASC
                LIMIT ?
                """, this::map, now, limit);
    }

    public void markPublished(String eventId) {
        jdbc.update("""
                UPDATE subscription_reminder_event_outbox
                SET status = 'PUBLISHED', published_at = ?, last_error = NULL
                WHERE event_id = ? AND status = 'PENDING'
                """, LocalDateTime.now(), eventId);
    }

    public void reschedule(String eventId, int publishAttempts, LocalDateTime nextAttemptAt,
                           String safeError) {
        jdbc.update("""
                UPDATE subscription_reminder_event_outbox
                SET publish_attempts = ?, next_attempt_at = ?, last_error = ?
                WHERE event_id = ? AND status = 'PENDING'
                """, publishAttempts + 1, nextAttemptAt, safeError, eventId);
    }

    public int deletePublishedBefore(LocalDateTime cutoff) {
        return jdbc.update("""
                DELETE FROM subscription_reminder_event_outbox
                WHERE status = 'PUBLISHED' AND created_at < ?
                """, cutoff);
    }

    public long countPending() {
        Long count = jdbc.queryForObject("""
                SELECT COUNT(*) FROM subscription_reminder_event_outbox WHERE status = 'PENDING'
                """, Long.class);
        return count == null ? 0L : count;
    }

    private OutboxMessage map(ResultSet rs, int row) throws SQLException {
        return new OutboxMessage(rs.getString("event_id"), rs.getString("payload"),
                rs.getInt("publish_attempts"));
    }

    public record OutboxMessage(String eventId, String payload, int publishAttempts) {}
}
