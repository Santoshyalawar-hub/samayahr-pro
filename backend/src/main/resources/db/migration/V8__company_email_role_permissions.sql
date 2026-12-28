CREATE TABLE email_role_permission (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    company_id BIGINT NOT NULL,
    role_key VARCHAR(24) NOT NULL,
    can_send BOOLEAN NOT NULL DEFAULT FALSE,
    allowed_categories TEXT NOT NULL,
    updated_by BIGINT NOT NULL,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_permission_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT uq_email_role_permission_company_role UNIQUE (company_id, role_key)
);
