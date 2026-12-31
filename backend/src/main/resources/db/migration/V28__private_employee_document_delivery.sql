ALTER TABLE documents
    ADD COLUMN file_resource_type VARCHAR(20) NULL,
    ADD COLUMN file_access_type VARCHAR(20) NULL,
    ADD COLUMN signed_file_resource_type VARCHAR(20) NULL,
    ADD COLUMN signed_file_access_type VARCHAR(20) NULL;
