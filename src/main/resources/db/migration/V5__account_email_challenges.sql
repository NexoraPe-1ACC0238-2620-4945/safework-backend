-- No implicit verification of existing accounts. Verification does not gate membership.
ALTER TABLE users ADD COLUMN email_verified_at DATETIME(6) NULL;
CREATE TABLE account_challenges (
    id VARCHAR(80) NOT NULL PRIMARY KEY,
    token_hash VARCHAR(64) NOT NULL,
    issued_at DATETIME(6) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    security_version BIGINT NOT NULL
) ENGINE=InnoDB;
