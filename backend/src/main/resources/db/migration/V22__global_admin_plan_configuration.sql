ALTER TABLE subscription_plans
    ADD COLUMN description VARCHAR(500) NULL,
    ADD COLUMN price_amount DECIMAL(12, 2) NULL,
    ADD COLUMN currency_code CHAR(3) NOT NULL DEFAULT 'USD',
    ADD COLUMN duration_days INT NOT NULL DEFAULT 30,
    ADD COLUMN trial_days INT NOT NULL DEFAULT 0,
    ADD COLUMN employee_limit INT NULL,
    ADD COLUMN storage_limit VARCHAR(40) NULL;
