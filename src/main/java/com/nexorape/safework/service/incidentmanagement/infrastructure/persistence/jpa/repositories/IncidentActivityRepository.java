package com.nexorape.safework.service.incidentmanagement.infrastructure.persistence.jpa.repositories;

import com.nexorape.safework.service.incidentmanagement.domain.model.entities.IncidentActivity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface IncidentActivityRepository extends JpaRepository<IncidentActivity, Long> {
    List<IncidentActivity> findByIncidentIdOrderByIdDesc(Long incidentId, Pageable pageable);
}
