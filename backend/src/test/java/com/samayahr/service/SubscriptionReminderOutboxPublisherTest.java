package com.samayahr.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.samayahr.event.SubscriptionReminderRequestedEvent;
import com.samayahr.repository.SubscriptionReminderOutboxRepository;
import com.samayahr.repository.SubscriptionReminderOutboxRepository.OutboxMessage;

class SubscriptionReminderOutboxPublisherTest {

    @SuppressWarnings("unchecked")
    @Test
    void brokerAcknowledgementMarksThePersistedEventPublished() throws Exception {
        SubscriptionReminderOutboxRepository outbox = mock(SubscriptionReminderOutboxRepository.class);
        KafkaTemplate<String, SubscriptionReminderRequestedEvent> kafka = mock(KafkaTemplate.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        SubscriptionReminderRequestedEvent event = event();
        when(outbox.findDue(any(), eq(100))).thenReturn(List.of(new OutboxMessage(
                event.eventId().toString(), mapper.writeValueAsString(event), 0)));
        SendResult<String, SubscriptionReminderRequestedEvent> ack = mock(SendResult.class);
        when(kafka.send(eq(event.eventType()), eq(event.communicationId().toString()), eq(event)))
                .thenReturn(CompletableFuture.completedFuture(ack));
        SubscriptionReminderOutboxPublisher publisher = new SubscriptionReminderOutboxPublisher(
                outbox, kafka, mapper);

        publisher.publishDueEvents();

        verify(outbox).markPublished(event.eventId().toString());
    }

    @SuppressWarnings("unchecked")
    @Test
    void failedBrokerPublishStaysInOutboxWithADeferredRetry() throws Exception {
        SubscriptionReminderOutboxRepository outbox = mock(SubscriptionReminderOutboxRepository.class);
        KafkaTemplate<String, SubscriptionReminderRequestedEvent> kafka = mock(KafkaTemplate.class);
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        SubscriptionReminderRequestedEvent event = event();
        when(outbox.findDue(any(), eq(100))).thenReturn(List.of(new OutboxMessage(
                event.eventId().toString(), mapper.writeValueAsString(event), 0)));
        when(kafka.send(eq(event.eventType()), eq(event.communicationId().toString()), eq(event)))
                .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("offline")));
        SubscriptionReminderOutboxPublisher publisher = new SubscriptionReminderOutboxPublisher(
                outbox, kafka, mapper);

        publisher.publishDueEvents();

        verify(outbox).reschedule(eq(event.eventId().toString()), eq(0), any(),
                eq("Kafka publish failed: ExecutionException"));
    }

    private SubscriptionReminderRequestedEvent event() {
        return new SubscriptionReminderRequestedEvent(UUID.randomUUID(),
                SubscriptionReminderRequestedEvent.TYPE, 1, Instant.now(), "NORTH-01",
                41L, 82L, LocalDate.now().plusDays(2), 2,
                "SUBSCRIPTION:41:" + LocalDate.now().plusDays(2) + ":2");
    }
}
