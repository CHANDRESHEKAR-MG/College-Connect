ALTER TABLE user_account
    ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE user_account
    ADD COLUMN credential_version BIGINT NOT NULL DEFAULT 0;

ALTER TABLE student_profile
    ADD COLUMN college_email VARCHAR(254);
ALTER TABLE student_profile
    ADD COLUMN onboarding_email_status VARCHAR(30) NOT NULL DEFAULT 'NOT_QUEUED';

CREATE UNIQUE INDEX uk_student_college_email ON student_profile (college_email);

CREATE TABLE credential_email_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_id BIGINT NOT NULL,
    encrypted_payload VARCHAR(2000) NOT NULL,
    idempotency_key VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP(6),
    lease_until TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL,
    updated_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_credential_email_student FOREIGN KEY (student_id) REFERENCES student_profile (id),
    CONSTRAINT uk_credential_email_idempotency UNIQUE (idempotency_key),
    CONSTRAINT ck_credential_email_attempt_count CHECK (attempt_count >= 0)
);

CREATE INDEX ix_credential_email_status_next_attempt
    ON credential_email_outbox (status, next_attempt_at);
