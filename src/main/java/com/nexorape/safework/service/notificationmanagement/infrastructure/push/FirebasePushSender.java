package com.nexorape.safework.service.notificationmanagement.infrastructure.push;
import com.nexorape.safework.service.notificationmanagement.application.internal.outboundservices.PushSender;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.*;
import com.google.firebase.messaging.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
public class FirebasePushSender implements PushSender,org.springframework.beans.factory.DisposableBean {
    private final FirebaseApp app;
    public FirebasePushSender(@Value("${safework.push.enabled:false}") boolean enabled,
                              @Value("${safework.push.project-id:}") String projectId) throws java.io.IOException {
        if(!enabled) { app=null;return; }
        if(projectId.isBlank()) throw new IllegalStateException("FCM_PROJECT_ID is required when push is enabled.");
        app=FirebaseApp.initializeApp(FirebaseOptions.builder().setProjectId(projectId)
            .setCredentials(GoogleCredentials.getApplicationDefault()).setConnectTimeout(5000).setReadTimeout(5000).build(),
            "safework-"+UUID.randomUUID());
    }
    public boolean available() { return app!=null; }
    public boolean send(String token,UUID notificationId) {
        if(app==null) throw new IllegalStateException("Push is disabled.");
        var message=Message.builder().setToken(token)
            .setNotification(com.google.firebase.messaging.Notification.builder().setTitle("SafeWork")
                .setBody("You have a workplace update. Open SafeWork to view it.").build())
            .putData("notificationId",notificationId.toString())
            .setAndroidConfig(AndroidConfig.builder().setTtl(300000)
                .setNotification(AndroidNotification.builder().setChannelId("safework_updates").setTag(notificationId.toString()).build()).build()).build();
        try { FirebaseMessaging.getInstance(app).send(message);return true; }
        catch(FirebaseMessagingException ex) {
            if(ex.getMessagingErrorCode()==MessagingErrorCode.UNREGISTERED) return false;
            throw new IllegalStateException("Push delivery failed."); // Never log token or credential details.
        }
    }
    public void destroy() { if(app!=null) app.delete(); }
}
