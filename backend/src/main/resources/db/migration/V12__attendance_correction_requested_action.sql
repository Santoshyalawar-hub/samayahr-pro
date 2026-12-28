ALTER TABLE correction_requests
    ADD COLUMN requested_action VARCHAR(32) NOT NULL DEFAULT 'mark_present';
