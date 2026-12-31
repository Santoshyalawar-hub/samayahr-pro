ALTER TABLE policies
    ADD COLUMN file_public_id VARCHAR(500) NULL,
    ADD COLUMN file_resource_type VARCHAR(20) NULL,
    ADD COLUMN file_access_type VARCHAR(30) NULL;
