package com.nexorape.safework.service.notificationmanagement.application.internal.commandservices;
import com.nexorape.safework.service.iam.application.internal.security.AccessPolicy;
import com.nexorape.safework.service.notificationmanagement.application.internal.outboundservices.PushSender;
import com.nexorape.safework.service.notificationmanagement.domain.model.entities.PushDevice;
import com.nexorape.safework.service.notificationmanagement.infrastructure.persistence.jpa.repositories.PushDeviceRepository;
import com.nexorape.safework.service.shared.application.errors.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
@Service
public class PushDeviceService {
    private final PushDeviceRepository devices;
    private final AccessPolicy access;
    private final PushSender sender;
    public PushDeviceService(PushDeviceRepository devices,AccessPolicy access,PushSender sender) { this.devices=devices;this.access=access;this.sender=sender; }
    @Transactional(readOnly=true) public boolean available() { access.mobile(); return sender.available(); }
    @Transactional public void register(String token) {
        var user=access.mobile();
        if(!sender.available()) throw new ApiException(503,"PUSH_UNAVAILABLE","Push delivery is unavailable.");
        devices.saveAndFlush(new PushDevice(key(token),token,user.getId(),access.principal().getSessionId()));
        var owned=devices.findByUserIdOrderByRegisteredAtDesc(user.getId());
        if(owned.size()>5) devices.deleteAll(owned.subList(5,owned.size()));
    }
    @Transactional public void remove(String token) {
        var user=access.current();
        devices.findById(key(token)).filter(device -> device.getUserId().equals(user.getId())).ifPresent(devices::delete);
    }
    private String key(String token) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))); }
        catch(NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}
