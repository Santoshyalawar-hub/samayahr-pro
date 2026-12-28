CREATE TABLE email_oauth_state (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT NOT NULL,
    tenant_code VARCHAR(100) NOT NULL,
    requested_by BIGINT NOT NULL,
    display_name VARCHAR(160) NOT NULL,
    state_hash CHAR(64) NOT NULL,
    expires_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_oauth_state_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT uq_email_oauth_state_hash UNIQUE (state_hash),
    INDEX idx_email_oauth_state_hash (state_hash)
);
