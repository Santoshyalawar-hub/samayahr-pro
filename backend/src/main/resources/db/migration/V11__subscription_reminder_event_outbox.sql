CREATE TABLE subscription_reminder_event_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT,
    event_id CHAR(36) NOT NULL,
    event_type VARCHAR(160) NOT NULL,
    communication_id BIGINT NOT NULL,
    tenant_code VARCHAR(128) NOT NULL,
    company_id BIGINT NOT NULL,
    payload JSON NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    publish_attempts INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at DATETIME NULL,
    last_error VARCHAR(500) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_subscription_reminder_outbox_event UNIQUE (event_id),
    CONSTRAINT uq_subscription_reminder_outbox_communication UNIQUE (communication_id),
    INDEX idx_subscription_reminder_outbox_due (status, next_attempt_at, created_at)
);
