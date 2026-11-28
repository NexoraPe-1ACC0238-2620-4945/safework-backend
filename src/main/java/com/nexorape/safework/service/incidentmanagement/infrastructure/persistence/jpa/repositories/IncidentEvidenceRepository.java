package com.nexorape.safework.service.incidentmanagement.infrastructure.persistence.jpa.repositories;
import com.nexorape.safework.service.incidentmanagement.domain.model.entities.IncidentEvidence;
import org.springframework.data.jpa.repository.JpaRepository;
public interface IncidentEvidenceRepository extends JpaRepository<IncidentEvidence,Long> {}
