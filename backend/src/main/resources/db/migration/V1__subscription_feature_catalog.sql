-- Safe additive schema for subscription feature management.
-- Existing company records and their `companies.plan` values are preserved.
-- The application startup registry seeds known plans/features and creates
-- missing plan_features rows with existing catalog grants on first install;
-- newly registered feature grants are disabled by default.

CREATE TABLE IF NOT EXISTS subscription_plans (
    id BIGINT NOT NULL AUTO_INCREMENT,
    plan_key VARCHAR(80) NOT NULL,
    name VARCHAR(120) NOT NULL,
    active BIT NOT NULL DEFAULT b'1',
    PRIMARY KEY (id),
    CONSTRAINT uk_subscription_plan_key UNIQUE (plan_key)
);

CREATE TABLE IF NOT EXISTS application_features (
    id BIGINT NOT NULL AUTO_INCREMENT,
    feature_key VARCHAR(100) NOT NULL,
    name VARCHAR(140) NOT NULL,
    description VARCHAR(500) NULL,
    category VARCHAR(80) NOT NULL,
    active BIT NOT NULL DEFAULT b'1',
    PRIMARY KEY (id),
    CONSTRAINT uk_application_feature_key UNIQUE (feature_key)
);

CREATE TABLE IF NOT EXISTS plan_features (
    id BIGINT NOT NULL AUTO_INCREMENT,
    plan_id BIGINT NOT NULL,
    feature_id BIGINT NOT NULL,
    enabled BIT NOT NULL DEFAULT b'0',
    PRIMARY KEY (id),
    CONSTRAINT uk_plan_feature UNIQUE (plan_id, feature_id),
    CONSTRAINT fk_plan_features_plan FOREIGN KEY (plan_id) REFERENCES subscription_plans (id),
    CONSTRAINT fk_plan_features_feature FOREIGN KEY (feature_id) REFERENCES application_features (id)
);
