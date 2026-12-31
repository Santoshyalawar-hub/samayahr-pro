ALTER TABLE hr_documents
    ADD COLUMN original_file_resource_type VARCHAR(20) NULL,
    ADD COLUMN original_file_access_type VARCHAR(30) NULL,
    ADD COLUMN signed_file_resource_type VARCHAR(20) NULL,
    ADD COLUMN signed_file_access_type VARCHAR(30) NULL;
