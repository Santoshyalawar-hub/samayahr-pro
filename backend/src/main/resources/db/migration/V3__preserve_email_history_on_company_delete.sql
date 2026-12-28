ALTER TABLE email_communication
    DROP FOREIGN KEY fk_email_communication_company;

ALTER TABLE email_communication
    ADD CONSTRAINT fk_email_communication_company
    FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE SET NULL;
