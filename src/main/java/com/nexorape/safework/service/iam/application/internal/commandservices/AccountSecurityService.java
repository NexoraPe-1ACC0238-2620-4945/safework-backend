package com.nexorape.safework.service.iam.application.internal.commandservices;

import com.nexorape.safework.service.iam.domain.model.aggregates.User;
import com.nexorape.safework.service.iam.domain.model.entities.AccountChallenge;
import com.nexorape.safework.service.iam.domain.model.valueobjects.user.*;
import com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.*;
import com.nexorape.safework.service.iam.application.internal.outboundservices.mail.AccountMailSender;
import com.nexorape.safework.service.iam.application.internal.outboundservices.hashing.HashingService;
import com.nexorape.safework.service.iam.application.internal.security.*;
import com.nexorape.safework.service.shared.application.errors.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

@Service
public class AccountSecurityService {
    private final UserRepository users;
    private final AccountChallengeRepository challenges;
    private final AccountMailSender mail;
    private final HashingService hashing;
    private final SessionRegistry sessions;
    private final AccessPolicy access;
    private final SecureRandom random=new SecureRandom();
    public AccountSecurityService(UserRepository users,AccountChallengeRepository challenges,AccountMailSender mail,
            HashingService hashing,SessionRegistry sessions,AccessPolicy access) {
        this.users=users;this.challenges=challenges;this.mail=mail;this.hashing=hashing;this.sessions=sessions;this.access=access;
    }
    public record VerificationStatus(boolean verified,boolean emailDeliveryAvailable) {}
    @Transactional(readOnly=true)
    public VerificationStatus status() { return new VerificationStatus(access.current().getEmailVerifiedAt()!=null,mail.available()); }

    @Transactional
    public void requestReset(String email) {
        requireDelivery();
        users.lockByEmail(new EmailAddress(email).address()).filter(User::isEnabled).ifPresent(user -> issue(user,true));
    }
    @Transactional
    public void requestVerification() {
        requireDelivery();
        var user=access.current();
        if(user.getEmailVerifiedAt()==null) issue(user,false);
    }
    private void requireDelivery() {
        if(!mail.available()) throw new ApiException(503,"DELIVERY_UNAVAILABLE","Email delivery is temporarily unavailable.");
    }
    private void issue(User user,boolean reset) {
        String id=key(user,reset);
        Instant now=Instant.now();
        var previous=challenges.findById(id);
        // Persisted per-account cooldown also applies across backend instances.
        if(previous.isPresent() && previous.get().getIssuedAt().plusSeconds(60).isAfter(now)) return;
        byte[] bytes=new byte[32];random.nextBytes(bytes);
        String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        challenges.save(new AccountChallenge(id,digest(token),user.getSecurityVersion(),now));
        mail.sendCode(user.getEmail(),token,reset);
    }
    @Transactional
    public void confirmReset(String email,String token,String password) {
        PasswordRules.validate(password);
        var user=users.lockByEmail(new EmailAddress(email).address()).filter(User::isEnabled).orElseThrow(this::invalidCode);
        consume(user,true,token);
        user.setPasswordHash(hashing.encode(password));user.invalidateSessions();
        sessions.revokeAll(user);
    }
    @Transactional
    public VerificationStatus confirmVerification(String token) {
        var user=access.current();
        consume(user,false,token);
        user.setEmailVerifiedAt(Instant.now());
        return new VerificationStatus(true,mail.available());
    }
    private void consume(User user,boolean reset,String token) {
        var challenge=challenges.findById(key(user,reset)).orElseThrow(this::invalidCode);
        Instant now=Instant.now();
        if(challenge.getConsumedAt()!=null || !challenge.getExpiresAt().isAfter(now)
            || challenge.getSecurityVersion()!=user.getSecurityVersion()
            || !MessageDigest.isEqual(challenge.getTokenHash().getBytes(StandardCharsets.US_ASCII),
                digest(token).getBytes(StandardCharsets.US_ASCII))) throw invalidCode();
        challenge.consume(now);
    }
    private String key(User user,boolean reset) { return user.getId()+":"+(reset?"RESET":"VERIFY"); }
    private ApiException invalidCode() { return new ApiException(400,"INVALID_CODE","Code is invalid or expired."); }
    private String digest(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch(NoSuchAlgorithmException ex) { throw new IllegalStateException("SHA-256 unavailable",ex); }
    }
}
