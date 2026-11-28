package com.nexorape.safework.service.incidentmanagement.application.internal.commandservices;
import com.nexorape.safework.service.iam.application.internal.security.AccessPolicy;
import com.nexorape.safework.service.iam.domain.model.aggregates.User;
import com.nexorape.safework.service.incidentmanagement.domain.model.aggregates.Incident;
import com.nexorape.safework.service.incidentmanagement.domain.model.entities.Assignment;
import com.nexorape.safework.service.incidentmanagement.domain.model.commands.assignment.*;
import com.nexorape.safework.service.incidentmanagement.domain.model.commands.incident.*;
import com.nexorape.safework.service.incidentmanagement.domain.model.events.*;
import com.nexorape.safework.service.incidentmanagement.domain.model.valueobjects.assignment.AssignmentPriority;
import com.nexorape.safework.service.incidentmanagement.domain.services.IncidentCommandService;
import com.nexorape.safework.service.incidentmanagement.infrastructure.persistence.jpa.repositories.*;
import com.nexorape.safework.service.shared.application.errors.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.context.ApplicationEventPublisher;
import java.util.Optional;
import com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.UserRepository;
import com.nexorape.safework.service.incidentmanagement.interfaces.rest.resources.incident.IncidentActivityResource;
import com.nexorape.safework.service.shared.domain.model.valueobjects.TextRules;
@Service @Transactional
public class IncidentCommandServiceImpl implements IncidentCommandService {
    private final IncidentRepository incidents; private final AssignmentRepository assignments; private final AccessPolicy access; private final ApplicationEventPublisher events;
    private final UserRepository users; private final IncidentActivityService activity;
    public IncidentCommandServiceImpl(IncidentRepository incidents,AssignmentRepository assignments,AccessPolicy access,
            ApplicationEventPublisher events,UserRepository users,IncidentActivityService activity) {
        this.incidents=incidents;this.assignments=assignments;this.access=access;this.events=events;this.users=users;this.activity=activity;
    }
    private Incident lock(Long id,User actor) { if(id==null || id<=0) throw ApiException.validation(); var item=incidents.lockByIdAndCompany(id,actor.getCompanyId()).orElseThrow(ApiException::notFound); item.getUser().getFullName(); if(item.getAssignment()!=null) item.getAssignment().getUser().getFullName(); return item; }
    private void responsible(Incident item,User actor) {
        if(item.getAssignment()==null) throw ApiException.state();
        if(!item.getAssignment().getUserId().equals(actor.getId())) throw new ApiException(403,"NOT_RESPONSIBLE","Only the responsible user may perform this operation.");
    }
    public Optional<Incident> handle(CreateIncidentCommand command) {
        var actor=access.mobile();
        if(!actor.getId().equals(command.userId()) || !actor.getCompanyId().equals(command.companyId())) throw ApiException.validation();
        var item=incidents.saveAndFlush(new Incident(actor,actor.getCompany(),command));
        activity.record(item,actor,"REPORTED",null,null,null);
        events.publishEvent(new IncidentCreatedEvent(item.getId(),item.getTitle(),item.getDescription(),item.getCompanyId(),actor.getId())); return Optional.of(item);
    }
    public Optional<Assignment> handle(CreateAssignmentCommand command) {
        var actor=access.employer(); if(!actor.getId().equals(command.userId())) throw ApiException.validation();
        var item=lock(command.incidentId(),actor);
        var assignee=approved(command.assigneeId()==null?actor.getId():command.assigneeId(),actor);
        item.assignTo(assignee); incidents.saveAndFlush(item);
        audit(item,actor,"ASSIGNED",null,assignee.getId(),null);
        return Optional.of(item.getAssignment());
    }
    public Optional<Incident> handle(StartIncidentProgressCommand command) {
        var actor=access.mobile(); var item=lock(command.incidentId(),actor); responsible(item,actor);
        if(!actor.getId().equals(command.userId())) throw ApiException.validation();
        item.startProgress(); incidents.saveAndFlush(item);
        audit(item,actor,"STARTED",null,actor.getId(),null); return Optional.of(item);
    }
    public Optional<Incident> handle(CloseIncidentCommand command) {
        var actor=access.employer(); var item=lock(command.incidentId(),actor);
        if(!actor.getId().equals(command.userId())) throw ApiException.validation();
        item.close(); incidents.saveAndFlush(item);
        audit(item,actor,"CLOSED",null,item.getAssignment().getUserId(),null); return Optional.of(item);
    }
    public Optional<Assignment> handle(UpdateAssignmentPriorityCommand command) {
        var actor=access.mobile(); var assignment=assignments.findById(command.assignmentId()).orElseThrow(ApiException::notFound);
        var item=lock(assignment.getIncidentId(),actor); if(!access.has(actor,"EMPLOYER")) throw ApiException.forbidden(); if ("CLOSED".equals(item.getStatus())) throw ApiException.state(); assignment.updatePriority(AssignmentPriority.valueOf(command.priority())); return Optional.of(assignments.saveAndFlush(assignment));
    }
    private User approved(Long id,User actor) {
        if(id==null || id<=0) throw ApiException.validation();
        var member=users.lockById(id).orElseThrow(ApiException::notFound);
        if(!actor.getCompanyId().equals(member.getCompanyId())) throw ApiException.notFound();
        if(!member.isEnabled() || !member.isMembershipActive() ||
                (!access.has(member,"WORKER") && !access.has(member,"EMPLOYER"))) throw ApiException.forbidden();
        return member;
    }
    private IncidentActivityResource audit(Incident item,User actor,String type,String details,Long related,Long previous) {
        var row=activity.record(item,actor,type,details,related,previous);
        events.publishEvent(new IncidentWorkflowEvent(item.getId(),actor.getId(),type,previous));
        return row;
    }
    public Incident reassign(Long id,Long assigneeId) {
        var actor=access.employer(); var item=lock(id,actor);
        var member=approved(assigneeId,actor);
        if(item.getAssignment()==null) throw ApiException.state();
        var previous=item.getAssignment().getUserId();
        item.reassignTo(member); incidents.saveAndFlush(item);
        audit(item,actor,"REASSIGNED",null,member.getId(),previous); return item;
    }
    public Incident submitResolution(Long id,String text) {
        var actor=access.mobile(); var item=lock(id,actor); responsible(item,actor);
        var value=TextRules.normalized(text,4000);
        item.submitResolution(); incidents.saveAndFlush(item);
        audit(item,actor,"RESOLUTION_SUBMITTED",value,actor.getId(),null); return item;
    }
    public Incident returnResolution(Long id,String reason) {
        var actor=access.employer(); var item=lock(id,actor);
        var value=TextRules.normalized(reason,2000);
        item.returnResolution(); incidents.saveAndFlush(item);
        audit(item,actor,"RESOLUTION_RETURNED",value,item.getAssignment().getUserId(),null); return item;
    }
    public IncidentActivityResource comment(Long id,String text) {
        var actor=access.mobile(); var item=lock(id,actor); activity.requireParticipant(item,actor);
        return audit(item,actor,"COMMENT",TextRules.normalized(text,2000),null,null);
    }
    public Optional<Incident> handle(UpdateIncidentDocumentCommand command) {
        var actor=access.mobile(); var item=lock(command.incidentId(),actor); if(!item.getUserId().equals(actor.getId())) responsible(item,actor);
        item.updateDocumentUrl(command.documentUrl()); return Optional.of(incidents.saveAndFlush(item));
    }
}
