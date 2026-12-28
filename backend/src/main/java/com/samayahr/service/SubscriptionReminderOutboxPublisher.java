package com.samayahr.service;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.samayahr.event.SubscriptionReminderRequestedEvent;
import com.samayahr.repository.SubscriptionReminderOutboxRepository;

@Component
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class SubscriptionReminderOutboxPublisher {
    private static final Logger log = LoggerFactory.getLogger(SubscriptionReminderOutboxPublisher.class);
    private final SubscriptionReminderOutboxRepository outbox;
    private final KafkaTemplate<String, SubscriptionReminderRequestedEvent> kafka;
    private final ObjectMapper mapper;
    @Autowired(required = false) private MeterRegistry meterRegistry;
    @Value("${app.kafka.outbox-retention-days:90}") private int retentionDays = 90;

    public SubscriptionReminderOutboxPublisher(SubscriptionReminderOutboxRepository outbox,
            KafkaTemplate<String, SubscriptionReminderRequestedEvent> kafka, ObjectMapper mapper) {
        this.outbox = outbox;
        this.kafka = kafka;
        this.mapper = mapper;
    }

    @PostConstruct
    void registerPendingGauge() {
        if (meterRegistry != null) {
            Gauge.builder("samayahr.kafka.subscription.reminder.outbox.pending", outbox,
                    SubscriptionReminderOutboxRepository::countPending)
                    .register(meterRegistry);
        }
    }

    @Scheduled(fixedDelayString = "${app.kafka.outbox-poll-interval-ms:5000}")
    public void publishDueEvents() {
        for (var message : outbox.findDue(LocalDateTime.now(), 100)) {
            try {
                SubscriptionReminderRequestedEvent event = mapper.readValue(message.payload(),
                        SubscriptionReminderRequestedEvent.class);
                kafka.send(event.eventType(), event.communicationId().toString(), event)
                        .get(6, TimeUnit.SECONDS);
                outbox.markPublished(message.eventId());
                count("published");
            } catch (Exception error) {
                long delaySeconds = Math.min(900L, 1L << Math.min(message.publishAttempts(), 9));
                outbox.reschedule(message.eventId(), message.publishAttempts(),
                        LocalDateTime.now().plusSeconds(delaySeconds),
                        "Kafka publish failed: " + error.getClass().getSimpleName());
                log.warn("Subscription reminder event publish failed; eventId={}, retryDelaySeconds={}",
                        message.eventId(), delaySeconds);
                count("publish_failed");
                break;
            }
        }
    }

    @Scheduled(cron = "0 10 3 * * *")
    public void cleanPublishedOutboxEvents() {
        if (retentionDays > 0) {
            outbox.deletePublishedBefore(LocalDateTime.now().minusDays(retentionDays));
        }
    }

    private void count(String result) {
        if (meterRegistry != null) {
            Counter.builder("samayahr.kafka.subscription.reminder.outbox")
                    .tag("result", result).register(meterRegistry).increment();
        }
    }
}
