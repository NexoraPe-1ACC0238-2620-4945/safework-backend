package com.nexorape.safework.service.iam.domain.model.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity @Getter @NoArgsConstructor
public class AccountChallenge {
    @Id @Column(length=80) private String id;
    @Column(nullable=false,length=64) private String tokenHash;
    @Column(nullable=false) private Instant issuedAt;
    @Column(nullable=false) private Instant expiresAt;
    private Instant consumedAt;
    @Column(nullable=false) private long securityVersion;

    public AccountChallenge(String id,String tokenHash,long securityVersion,Instant now) {
        this.id=id; this.tokenHash=tokenHash; this.securityVersion=securityVersion;
        this.issuedAt=now; this.expiresAt=now.plusSeconds(900);
    }
    public void consume(Instant now) { consumedAt=now; }
}
