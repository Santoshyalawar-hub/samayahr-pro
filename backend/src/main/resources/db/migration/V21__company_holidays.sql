CREATE TABLE company_holidays (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_code VARCHAR(120) NOT NULL,
    company_id BIGINT NOT NULL,
    holiday_date DATE NOT NULL,
    holiday_name VARCHAR(160) NOT NULL,
    repeats_annually BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_company_holiday_date (tenant_code, company_id, holiday_date, active)
);
