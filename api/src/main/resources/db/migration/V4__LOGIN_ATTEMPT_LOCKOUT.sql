ALTER TABLE users
    ADD COLUMN failed_login_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN lockout_until TIMESTAMPTZ,
    ADD CONSTRAINT ck_users_failed_login_attempts CHECK (failed_login_attempts >= 0);
