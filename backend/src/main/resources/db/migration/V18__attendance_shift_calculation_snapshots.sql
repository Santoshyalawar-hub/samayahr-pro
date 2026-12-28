ALTER TABLE attendance_sessions
    ADD COLUMN scheduled_shift_start TIME NULL,
    ADD COLUMN scheduled_shift_end TIME NULL,
    ADD COLUMN shift_grace_period_minutes INT NULL,
    ADD COLUMN shift_break_duration_minutes INT NULL,
    ADD COLUMN late_arrival_minutes INT NOT NULL DEFAULT 0,
    ADD COLUMN early_departure_minutes INT NOT NULL DEFAULT 0,
    ADD COLUMN overtime_seconds INT NOT NULL DEFAULT 0;
