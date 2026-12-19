ALTER TABLE credential_email_outbox
    ADD COLUMN email_type VARCHAR(30) NOT NULL DEFAULT 'ONBOARDING';

CREATE TABLE student_password_reset (
    id BIGINT NOT NULL AUTO_INCREMENT,
    account_id BIGINT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    credential_version BIGINT NOT NULL,
    expires_at TIMESTAMP(6) NOT NULL,
    used_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_student_password_reset_account FOREIGN KEY (account_id) REFERENCES user_account (id),
    CONSTRAINT uk_student_password_reset_hash UNIQUE (token_hash)
);

CREATE INDEX ix_student_password_reset_account_expiry
    ON student_password_reset (account_id, expires_at, used_at);
