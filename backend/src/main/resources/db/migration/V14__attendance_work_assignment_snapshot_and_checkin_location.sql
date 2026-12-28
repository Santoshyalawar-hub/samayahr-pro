ALTER TABLE attendance_sessions
    ADD COLUMN work_assignment_id BIGINT NULL,
    ADD COLUMN work_mode VARCHAR(24) NULL,
    ADD COLUMN shift_id BIGINT NULL,
    ADD COLUMN office_id BIGINT NULL,
    ADD COLUMN check_in_latitude DECIMAL(10,7) NULL,
    ADD COLUMN check_in_longitude DECIMAL(10,7) NULL,
    ADD COLUMN check_in_accuracy_meters DECIMAL(8,2) NULL,
    ADD COLUMN check_in_distance_meters DECIMAL(10,2) NULL,
    ADD INDEX idx_attendance_assignment (work_assignment_id);
