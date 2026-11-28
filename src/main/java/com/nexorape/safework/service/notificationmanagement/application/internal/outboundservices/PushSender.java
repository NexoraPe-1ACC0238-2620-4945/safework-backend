package com.nexorape.safework.service.notificationmanagement.application.internal.outboundservices;
import java.util.UUID;
public interface PushSender {
    boolean available();
    /** False means this device registration is no longer valid. Exceptions are retried. */
    boolean send(String deviceToken,UUID notificationId);
}
