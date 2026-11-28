package com.nexorape.safework.service.incidentmanagement.domain.model.entities;

import jakarta.persistence.*;
import lombok.Getter;
import java.time.Instant;

@Entity
@Getter
public class IncidentActivity {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY)
    private Long id;
    @Column(nullable=false) private Long incidentId;
    @Column(nullable=false) private Long actorId;
    @Column(nullable=false,length=120) private String actorName;
    @Column(nullable=false,length=40) private String eventType;
    @Column(length=4000) private String details;
    private Long relatedUserId;
    private Long previousUserId;
    @Column(nullable=false) private Instant occurredAt;

    protected IncidentActivity() {}

    public IncidentActivity(Long incidentId, Long actorId, String actorName, String eventType,
                            String details, Long relatedUserId, Long previousUserId) {
        this.incidentId=incidentId;
        this.actorId=actorId;
        this.actorName=actorName;
        this.eventType=eventType;
        this.details=details;
        this.relatedUserId=relatedUserId;
        this.previousUserId=previousUserId;
        this.occurredAt=Instant.now();
    }
}
