CREATE TABLE dev_admin_password_initialization (
    initialization_key VARCHAR(60) NOT NULL,
    initialized_at TIMESTAMP(6),
    PRIMARY KEY (initialization_key)
);

INSERT INTO dev_admin_password_initialization (initialization_key, initialized_at)
VALUES ('ADMIN_TEST_PASSWORD', NULL);
