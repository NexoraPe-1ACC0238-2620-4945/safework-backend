package com.nexorape.safework.service.incidentmanagement.application.internal.commandservices;

import com.nexorape.safework.service.iam.application.internal.security.AccessPolicy;
import com.nexorape.safework.service.iam.domain.model.aggregates.User;
import com.nexorape.safework.service.incidentmanagement.domain.model.aggregates.Incident;
import com.nexorape.safework.service.incidentmanagement.domain.model.entities.IncidentActivity;
import com.nexorape.safework.service.incidentmanagement.infrastructure.persistence.jpa.repositories.*;
import com.nexorape.safework.service.incidentmanagement.interfaces.rest.resources.incident.IncidentActivityResource;
import com.nexorape.safework.service.shared.application.errors.ApiException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class IncidentActivityService {
    private final IncidentActivityRepository activities;
    private final IncidentRepository incidents;
    private final AccessPolicy access;
    private final com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.UserRepository users;
    public IncidentActivityService(IncidentActivityRepository activities, IncidentRepository incidents, AccessPolicy access,
            com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.UserRepository users) {
        this.activities=activities; this.incidents=incidents; this.access=access; this.users=users;
    }
    @Transactional(readOnly=true)
    public List<com.nexorape.safework.service.incidentmanagement.interfaces.rest.resources.incident.AssigneeOptionResource> assignees(Long id,int page) {
        if (page<0 || page>10000) throw ApiException.validation();
        var actor=access.employer();
        incidents.findVisible(id,actor.getCompanyId()).orElseThrow(ApiException::notFound);
        return users.findEligibleAssignees(actor.getCompanyId(),PageRequest.of(page,20)).stream()
                .map(u -> new com.nexorape.safework.service.incidentmanagement.interfaces.rest.resources.incident.AssigneeOptionResource(u.getId(),u.getFullName())).toList();
    }
    public void requireParticipant(Incident item, User actor) {
        if (!item.getCompanyId().equals(actor.getCompanyId())) throw ApiException.notFound();
        if (!access.has(actor,"EMPLOYER") && !item.getUserId().equals(actor.getId())
                && (item.getAssignment()==null || !item.getAssignment().getUserId().equals(actor.getId()))) {
            throw ApiException.forbidden();
        }
    }
    @Transactional(readOnly=true)
    public List<IncidentActivityResource> list(Long incidentId,int page) {
        if (page<0 || page>10000) throw ApiException.validation();
        var actor=access.mobile();
        var item=incidents.findVisible(incidentId,actor.getCompanyId()).orElseThrow(ApiException::notFound);
        requireParticipant(item,actor);
        return activities.findByIncidentIdOrderByIdDesc(incidentId,PageRequest.of(page,50))
                .stream().map(IncidentActivityResource::from).toList();
    }
    @Transactional(propagation=Propagation.MANDATORY)
    public IncidentActivityResource record(Incident item,User actor,String type,String details,Long related,Long previous) {
        return IncidentActivityResource.from(activities.save(new IncidentActivity(item.getId(),actor.getId(),
                actor.getFullName(),type,details,related,previous)));
    }
}
