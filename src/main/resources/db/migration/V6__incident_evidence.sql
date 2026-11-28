-- One bounded file per incident; downloads remain authenticated and company-scoped.
CREATE TABLE incident_evidences (
    incident_id BIGINT NOT NULL PRIMARY KEY,
    filename VARCHAR(120) NOT NULL,
    content_type VARCHAR(40) NOT NULL,
    content MEDIUMBLOB NOT NULL,
    uploaded_at DATETIME(6) NOT NULL,
    uploaded_by BIGINT NOT NULL,
    CONSTRAINT fk_evidence_incident FOREIGN KEY (incident_id) REFERENCES incidents(id) ON DELETE CASCADE
) ENGINE=InnoDB;
