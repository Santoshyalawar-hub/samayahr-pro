package com.samayahr.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.annotation.EnableKafkaRetryTopic;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.retry.annotation.Backoff;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import com.samayahr.event.SubscriptionReminderRequestedEvent;

@Component
@EnableKafka
@EnableKafkaRetryTopic
@ConditionalOnProperty(name = "app.kafka.enabled", havingValue = "true")
public class SubscriptionReminderKafkaConsumer {
    private final SubscriptionReminderService reminders;
    @Autowired(required = false) private MeterRegistry meterRegistry;

    public SubscriptionReminderKafkaConsumer(SubscriptionReminderService reminders) {
        this.reminders = reminders;
    }

    @RetryableTopic(attempts = "4", backoff = @Backoff(delay = 1000, multiplier = 2.0, maxDelay = 15000),
            dltTopicSuffix = ".DLT")
    @KafkaListener(topics = "${app.kafka.subscription-reminder-topic}",
            groupId = "${spring.kafka.consumer.group-id}")
    public void consume(SubscriptionReminderRequestedEvent event) {
        reminders.processQueuedReminder(event);
        count("processed");
    }

    @DltHandler
    public void deadLetter(SubscriptionReminderRequestedEvent event) {
        reminders.markReminderDeadLetter(event);
        count("dead_lettered");
    }

    private void count(String result) {
        if (meterRegistry != null) {
            Counter.builder("samayahr.kafka.subscription.reminder.consumer")
                    .tag("result", result).register(meterRegistry).increment();
        }
    }
}
