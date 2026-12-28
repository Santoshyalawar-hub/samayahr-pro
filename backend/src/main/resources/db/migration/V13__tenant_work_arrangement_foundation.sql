CREATE TABLE tenant_work_policies (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_code VARCHAR(120) NOT NULL,
    company_id BIGINT NOT NULL,
    wfo_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    wfh_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    hybrid_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    rotational_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    flexible_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    default_geofence_radius_meters INT NOT NULL DEFAULT 100,
    time_zone VARCHAR(80) NOT NULL DEFAULT 'Asia/Kolkata',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_tenant_work_policy_tenant UNIQUE (tenant_code),
    INDEX idx_tenant_work_policy_company (company_id)
);

CREATE TABLE office_locations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_code VARCHAR(120) NOT NULL,
    company_id BIGINT NOT NULL,
    office_name VARCHAR(160) NOT NULL,
    address TEXT NOT NULL,
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    geofence_radius_meters INT NOT NULL DEFAULT 100,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_office_tenant_company (tenant_code, company_id),
    INDEX idx_office_active (tenant_code, active)
);

CREATE TABLE company_shifts (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_code VARCHAR(120) NOT NULL,
    company_id BIGINT NOT NULL,
    shift_name VARCHAR(120) NOT NULL,
    shift_code VARCHAR(40) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    break_duration_minutes INT NOT NULL DEFAULT 0,
    grace_period_minutes INT NOT NULL DEFAULT 0,
    weekly_off_days VARCHAR(80) NULL,
    applicable_work_modes VARCHAR(160) NULL,
    effective_from DATE NULL,
    effective_to DATE NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uk_company_shift_code UNIQUE (tenant_code, shift_code),
    INDEX idx_shift_tenant_company (tenant_code, company_id),
    INDEX idx_shift_active (tenant_code, active)
);

CREATE TABLE employee_work_assignments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    tenant_code VARCHAR(120) NOT NULL,
    company_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    work_mode VARCHAR(24) NOT NULL,
    shift_id BIGINT NULL,
    primary_office_id BIGINT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE NULL,
    schedule_json JSON NULL,
    created_by BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_assignment_employee_effective (employee_id, effective_from, effective_to),
    INDEX idx_assignment_tenant_company (tenant_code, company_id),
    INDEX idx_assignment_shift (shift_id),
    INDEX idx_assignment_office (primary_office_id)
);
