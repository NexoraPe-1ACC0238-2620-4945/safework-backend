package com.nexorape.safework.service.notificationmanagement.domain.model.entities;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Getter @NoArgsConstructor
public class PushDevice {
    @Id @Column(length=64) private String id;
    @Column(nullable=false,length=4096) private String token;
    @Column(nullable=false) private Long userId;
    @Column(nullable=false) private UUID sessionId;
    @Column(nullable=false) private Instant registeredAt;
    public PushDevice(String id,String token,Long userId,UUID sessionId) {
        this.id=id;this.token=token;this.userId=userId;this.sessionId=sessionId;this.registeredAt=Instant.now();
    }
}
