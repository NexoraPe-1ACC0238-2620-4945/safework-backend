ALTER TABLE incidents MODIFY COLUMN status
    ENUM('ASSIGNED','CLOSED','IN_PROGRESS','OPEN','PENDING_REVIEW') NOT NULL;

CREATE TABLE incident_activities (
    id BIGINT NOT NULL AUTO_INCREMENT,
    incident_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_name VARCHAR(120) NOT NULL,
    event_type VARCHAR(40) NOT NULL,
    details VARCHAR(4000) NULL,
    related_user_id BIGINT NULL,
    previous_user_id BIGINT NULL,
    occurred_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    KEY idx_incident_activity (incident_id, id),
    CONSTRAINT fk_incident_activity_incident FOREIGN KEY (incident_id) REFERENCES incidents(id),
    CONSTRAINT fk_incident_activity_actor FOREIGN KEY (actor_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
