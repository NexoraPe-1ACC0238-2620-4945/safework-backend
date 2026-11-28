package com.nexorape.safework.service.incidentmanagement.domain.model.entities;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Getter @NoArgsConstructor
public class IncidentEvidence {
    @Id private Long incidentId;
    @Column(nullable=false,length=120) private String filename;
    @Column(nullable=false,length=40) private String contentType;
    @Lob @Column(nullable=false,columnDefinition="MEDIUMBLOB") private byte[] content;
    @Column(nullable=false) private Instant uploadedAt;
    @Column(nullable=false) private Long uploadedBy;
    public IncidentEvidence(Long incidentId,String filename,String contentType,byte[] content,Long uploadedBy) {
        this.incidentId=incidentId;this.filename=filename;this.contentType=contentType;
        this.content=content.clone();this.uploadedBy=uploadedBy;this.uploadedAt=Instant.now();
    }
}
