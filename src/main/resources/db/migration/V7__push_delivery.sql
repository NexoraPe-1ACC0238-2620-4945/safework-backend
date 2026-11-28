CREATE TABLE push_devices (
    id VARCHAR(64) NOT NULL PRIMARY KEY,
    token VARCHAR(4096) NOT NULL,
    user_id BIGINT NOT NULL,
    session_id BINARY(16) NOT NULL,
    registered_at DATETIME(6) NOT NULL,
    INDEX idx_push_user(user_id)
) ENGINE=InnoDB;
ALTER TABLE notifications
    ADD COLUMN push_attempts INT NOT NULL DEFAULT 0,
    ADD COLUMN next_push_at DATETIME(6) NULL,
    ADD COLUMN push_completed_at DATETIME(6) NULL;
-- Enabling push must not replay historical inbox messages.
UPDATE notifications SET push_completed_at=UTC_TIMESTAMP(6);
CREATE INDEX idx_notification_push ON notifications(push_completed_at,next_push_at,created_at);
