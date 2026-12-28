CREATE TABLE attendance_location_updates (
    id BIGINT NOT NULL AUTO_INCREMENT,
    session_id BIGINT NOT NULL,
    employee_id BIGINT NOT NULL,
    tenant_code VARCHAR(120) NOT NULL,
    company_id BIGINT NOT NULL,
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    accuracy_meters DECIMAL(8,2) NOT NULL,
    distance_meters DECIMAL(10,2) NOT NULL,
    inside_geofence BOOLEAN NOT NULL,
    recorded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    INDEX idx_attendance_location_session_time (session_id, recorded_at),
    INDEX idx_attendance_location_tenant_time (tenant_code, recorded_at)
);
