CREATE TABLE email_message (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT NOT NULL,
    tenant_code VARCHAR(100) NOT NULL,
    sender_account_id BIGINT NULL,
    sender_email VARCHAR(320) NULL,
    sender_name VARCHAR(160) NULL,
    to_addresses TEXT NOT NULL,
    cc_addresses TEXT NULL,
    bcc_addresses TEXT NULL,
    subject VARCHAR(255) NOT NULL,
    body_html MEDIUMTEXT NOT NULL,
    status VARCHAR(24) NOT NULL,
    category VARCHAR(40) NOT NULL DEFAULT 'GENERAL',
    created_by BIGINT NOT NULL,
    provider_reference VARCHAR(190) NULL,
    failure_reason VARCHAR(500) NULL,
    sent_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_message_company FOREIGN KEY (company_id) REFERENCES companies(id),
    CONSTRAINT fk_email_message_sender FOREIGN KEY (sender_account_id) REFERENCES email_provider_account(id),
    INDEX idx_email_message_company_created (company_id, created_at),
    INDEX idx_email_message_status (status)
);

CREATE TABLE email_message_attachment (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    message_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(120) NOT NULL,
    file_size BIGINT NOT NULL,
    content LONGBLOB NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_attachment_message FOREIGN KEY (message_id) REFERENCES email_message(id) ON DELETE CASCADE,
    CONSTRAINT fk_email_attachment_company FOREIGN KEY (company_id) REFERENCES companies(id),
    INDEX idx_email_attachment_message (message_id)
);
