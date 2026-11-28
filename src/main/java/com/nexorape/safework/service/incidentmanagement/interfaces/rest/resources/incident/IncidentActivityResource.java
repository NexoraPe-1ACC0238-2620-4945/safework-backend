package com.nexorape.safework.service.incidentmanagement.interfaces.rest.resources.incident;

import com.nexorape.safework.service.incidentmanagement.domain.model.entities.IncidentActivity;
import java.time.Instant;

public record IncidentActivityResource(Long id, Long actorId, String actorName, String eventType,
        String details, Long relatedUserId, Long previousUserId, Instant occurredAt) {
    public static IncidentActivityResource from(IncidentActivity row) {
        return new IncidentActivityResource(row.getId(),row.getActorId(),row.getActorName(),row.getEventType(),
                row.getDetails(),row.getRelatedUserId(),row.getPreviousUserId(),row.getOccurredAt());
    }
}
