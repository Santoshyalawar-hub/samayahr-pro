ALTER TABLE tenant_work_policies
    ADD COLUMN verify_check_out_location BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN continuous_location_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN location_retention_days INT NOT NULL DEFAULT 30,
    ADD COLUMN location_update_interval_seconds INT NOT NULL DEFAULT 30;

ALTER TABLE attendance_sessions
    ADD COLUMN check_out_latitude DECIMAL(10,7) NULL,
    ADD COLUMN check_out_longitude DECIMAL(10,7) NULL,
    ADD COLUMN check_out_accuracy_meters DECIMAL(8,2) NULL,
    ADD COLUMN check_out_distance_meters DECIMAL(10,2) NULL,
    ADD COLUMN required_work_seconds INT NULL,
    ADD COLUMN half_day_threshold_seconds INT NULL,
    ADD COLUMN flexible_core_start TIME NULL,
    ADD COLUMN flexible_core_end TIME NULL;
