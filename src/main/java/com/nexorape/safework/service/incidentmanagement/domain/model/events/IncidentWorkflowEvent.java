package com.nexorape.safework.service.incidentmanagement.domain.model.events;

public record IncidentWorkflowEvent(Long incidentId, Long actorId, String eventType, Long previousAssigneeId) {}
