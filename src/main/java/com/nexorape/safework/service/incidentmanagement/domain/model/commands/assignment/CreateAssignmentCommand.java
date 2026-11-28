package com.nexorape.safework.service.incidentmanagement.domain.model.commands.assignment;

public record CreateAssignmentCommand(
        Long incidentId,
        Long userId,
        Long assigneeId) {
    public CreateAssignmentCommand(Long incidentId, Long userId) {
        this(incidentId, userId, userId);
    }
}
