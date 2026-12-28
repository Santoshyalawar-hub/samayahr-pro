CREATE TABLE platform_maintenance_settings (
    id BIGINT NOT NULL PRIMARY KEY,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    message TEXT NOT NULL,
    estimated_completion_at DATETIME NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    updated_by VARCHAR(255) NULL
);

INSERT INTO platform_maintenance_settings (id, enabled, message)
VALUES (1, FALSE, 'SamayaHR is currently undergoing scheduled maintenance. Please try again later.');

ALTER TABLE companies
    ADD COLUMN expiry_date DATE NULL,
    ADD COLUMN onboarding_status VARCHAR(40) NOT NULL DEFAULT 'REGISTERED',
    ADD COLUMN welcome_email_status VARCHAR(30) NOT NULL DEFAULT 'NOT_SENT',
    ADD COLUMN invitation_email_status VARCHAR(30) NOT NULL DEFAULT 'NOT_SENT',
    ADD COLUMN invitation_sent_at DATETIME NULL;

CREATE TABLE email_communication (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    email_type VARCHAR(60) NOT NULL,
    company_id BIGINT NULL,
    tenant_code VARCHAR(100) NULL,
    recipient_email VARCHAR(320) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    trigger_event VARCHAR(100) NOT NULL,
    related_record_id VARCHAR(120) NULL,
    idempotency_key VARCHAR(190) NOT NULL,
    expiry_cycle_date DATE NULL,
    status VARCHAR(30) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    last_attempt_at DATETIME NULL,
    sent_at DATETIME NULL,
    failure_reason VARCHAR(500) NULL,
    next_retry_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_communication_company FOREIGN KEY (company_id) REFERENCES companies(id),
    CONSTRAINT uq_email_communication_idempotency UNIQUE (idempotency_key),
    CONSTRAINT uq_email_communication_cycle UNIQUE (email_type, company_id, expiry_cycle_date)
);

CREATE INDEX idx_email_communication_company_created
    ON email_communication (company_id, created_at);
CREATE INDEX idx_email_communication_retry
    ON email_communication (status, next_retry_at);
