ALTER TABLE companies
    ADD COLUMN subscription_status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    ADD COLUMN renewal_status VARCHAR(30) NULL;
