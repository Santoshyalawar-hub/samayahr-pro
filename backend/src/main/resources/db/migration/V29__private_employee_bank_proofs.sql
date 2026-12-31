ALTER TABLE employee_bank_details
    ADD COLUMN proof_document_resource_type VARCHAR(20) NULL,
    ADD COLUMN proof_document_access_type VARCHAR(20) NULL,
    ADD COLUMN proof_document_file_type VARCHAR(120) NULL,
    ADD COLUMN proof_document_file_name VARCHAR(255) NULL;
