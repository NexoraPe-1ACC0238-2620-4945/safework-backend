package com.nexorape.safework.service.notificationmanagement.application.internal.commandservices;
import com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.UserSessionRepository;
import com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.UserRepository;
import com.nexorape.safework.service.notificationmanagement.application.internal.outboundservices.PushSender;
import com.nexorape.safework.service.notificationmanagement.infrastructure.persistence.jpa.repositories.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.scheduling.annotation.*;
import java.time.Instant;
import java.util.UUID;

@Service @EnableScheduling
public class PushDeliveryService {
    private final NotificationRepository notifications;
    private final PushDeviceRepository devices;
    private final UserRepository users;
    private final UserSessionRepository sessions;
    private final PushSender sender;
    private final TransactionTemplate transactions;
    public PushDeliveryService(NotificationRepository notifications,PushDeviceRepository devices,UserRepository users,
            UserSessionRepository sessions,PushSender sender,PlatformTransactionManager manager) {
        this.notifications=notifications;this.devices=devices;this.users=users;this.sessions=sessions;this.sender=sender;
        transactions=new TransactionTemplate(manager);
    }
    @Scheduled(fixedDelayString="${safework.push.interval-ms:10000}",initialDelayString="${safework.push.interval-ms:10000}")
    public void deliverPending() {
        if(!sender.available()) return;
        for(var item:notifications.findTop20ByPushCompletedAtIsNullAndNextPushAtLessThanEqualOrderByCreatedAtAsc(Instant.now()))
            deliver(item.getId());
    }
    public void deliver(UUID id) {
        if(!sender.available()) return;
        transactions.executeWithoutResult(tx -> {
            var notification=notifications.lockForPush(id).orElse(null);
            if(notification==null || notification.getPushCompletedAt()!=null || notification.getNextPushAt().isAfter(Instant.now())) return;
            try {
                var user=users.findById(Long.parseLong(notification.getRecipientId())).orElse(null);
                if(user==null || !user.isEnabled() || !user.isMembershipActive() || user.getCompany()==null
                    || !user.getCompany().isActive() || !notification.getCompanyId().equals(user.getCompanyId())) {
                    notification.finishPush(false);return;
                }
                boolean accepted=false;
                for(var device:devices.findByUserIdOrderByRegisteredAtDesc(user.getId())) {
                    if(device.getRegisteredAt().isAfter(notification.getCreatedAt())) continue;
                    if(sessions.findById(device.getSessionId()).filter(session -> session.isActiveFor(user,Instant.now())).isEmpty()) {
                        devices.delete(device);continue;
                    }
                    if(sender.send(device.getToken(),notification.getId())) accepted=true;else devices.delete(device);
                }
                notification.finishPush(accepted);
            } catch(RuntimeException ex) {
                notification.retryPush();
            }
        });
    }
}
