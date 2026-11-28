package com.nexorape.safework.service.notificationmanagement.application.internal.eventhandlers;

import com.nexorape.safework.service.iam.domain.model.aggregates.User;
import com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.UserRepository;
import com.nexorape.safework.service.incidentmanagement.domain.model.aggregates.Incident;
import com.nexorape.safework.service.incidentmanagement.domain.model.events.*;
import com.nexorape.safework.service.incidentmanagement.infrastructure.persistence.jpa.repositories.IncidentRepository;
import com.nexorape.safework.service.notificationmanagement.domain.model.entities.Notification;
import com.nexorape.safework.service.notificationmanagement.infrastructure.persistence.jpa.repositories.NotificationRepository;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class NotificationEventListener {
    private final NotificationRepository notifications;
    private final IncidentRepository incidents;
    private final UserRepository users;
    public NotificationEventListener(NotificationRepository notifications,IncidentRepository incidents,UserRepository users) {
        this.notifications=notifications;this.incidents=incidents;this.users=users;
    }
    private boolean employer(User user) {
        return user.getRoles().stream().anyMatch(r -> r.getStringName().equals("EMPLOYER"));
    }
    private boolean mobile(User user) {
        return user.getRoles().stream().anyMatch(r -> r.getStringName().equals("EMPLOYER") || r.getStringName().equals("WORKER"));
    }
    private void send(Incident item,Long actor,String type,Long previous) {
        var company=item.getCompanyId();
        var active=users.findByCompany_IdAndEnabledTrueAndMembershipActiveTrue(company).stream()
                .filter(this::mobile).toList();
        var employers=new HashSet<Long>();
        active.stream().filter(this::employer).map(User::getId).forEach(employers::add);
        var recipients=new HashSet<Long>();
        Long reporter=item.getUserId();
        Long assignee=item.getAssignment()==null?null:item.getAssignment().getUserId();
        String subject=switch(type) {
            case "REPORTED" -> "Incident reported";
            case "ASSIGNED" -> "Incident assigned";
            case "REASSIGNED" -> "Incident reassigned";
            case "STARTED" -> "Incident work started";
            case "COMMENT" -> "New incident comment";
            case "RESOLUTION_SUBMITTED" -> "Incident resolution submitted";
            case "RESOLUTION_RETURNED" -> "Incident resolution returned";
            case "CLOSED" -> "Incident closed";
            default -> throw new IllegalArgumentException("Unknown workflow event");
        };
        switch(type) {
            case "REPORTED" -> recipients.addAll(employers);
            case "ASSIGNED" -> { recipients.add(reporter); recipients.add(assignee); }
            case "REASSIGNED" -> { recipients.add(reporter); recipients.add(assignee); recipients.add(previous); }
            case "STARTED", "RESOLUTION_SUBMITTED" -> { recipients.add(reporter); recipients.addAll(employers); }
            case "COMMENT" -> { recipients.add(reporter); recipients.add(assignee); recipients.addAll(employers); }
            case "RESOLUTION_RETURNED" -> recipients.add(assignee);
            case "CLOSED" -> { recipients.add(reporter); recipients.add(assignee); }
            default -> throw new IllegalArgumentException("Unknown workflow event");
        }
        recipients.remove(actor); recipients.remove(null);
        for (var member:active) if(recipients.contains(member.getId())) {
            notifications.save(new Notification(member.getId().toString(),subject,
                    subject+" (#"+item.getId()+"). Open SafeWork to view details.",company));
        }
    }
    @EventListener public void on(IncidentCreatedEvent event) {
        send(incidents.findVisible(event.incidentId(),event.companyId()).orElseThrow(),event.userId(),"REPORTED",null);
    }
    @EventListener public void on(IncidentWorkflowEvent event) {
        var item=incidents.findById(event.incidentId()).orElseThrow();
        send(item,event.actorId(),event.eventType(),event.previousAssigneeId());
    }
}
