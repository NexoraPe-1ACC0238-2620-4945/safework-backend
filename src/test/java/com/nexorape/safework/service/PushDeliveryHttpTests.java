package com.nexorape.safework.service;
import com.nexorape.safework.service.iam.domain.model.aggregates.*;
import com.nexorape.safework.service.iam.domain.model.valueobjects.*;
import com.nexorape.safework.service.iam.domain.model.valueobjects.user.EmailAddress;
import com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.*;
import com.nexorape.safework.service.iam.application.internal.outboundservices.hashing.HashingService;
import com.nexorape.safework.service.notificationmanagement.application.internal.outboundservices.PushSender;
import com.nexorape.safework.service.notificationmanagement.application.internal.commandservices.PushDeliveryService;
import com.nexorape.safework.service.notificationmanagement.domain.model.entities.Notification;
import com.nexorape.safework.service.notificationmanagement.infrastructure.persistence.jpa.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.test.context.ContextConfiguration;
import org.junit.jupiter.api.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT,properties="safework.push.interval-ms=3600000")
@ContextConfiguration(initializers=LocalTestDatabaseGuard.class)
@Import(PushDeliveryHttpTests.PushConfiguration.class)
@org.springframework.test.annotation.DirtiesContext
class PushDeliveryHttpTests {
    @TestConfiguration static class PushConfiguration { @Bean @Primary RecordingPush push(){return new RecordingPush();} }
    static class RecordingPush implements PushSender {
        int sent;boolean enabled=true,fail=false;
        public boolean available(){return enabled;}
        public boolean send(String token,UUID id){if(fail)throw new IllegalStateException("Synthetic failure");sent++;return true;}
    }
    @LocalServerPort int port;
    @Autowired RecordingPush push;
    @Autowired UserRepository users;
    @Autowired CompanyRepository companies;
    @Autowired RoleRepository roles;
    @Autowired HashingService hashing;
    @Autowired NotificationRepository notifications;
    @Autowired PushDeviceRepository devices;
    @Autowired PushDeliveryService delivery;
    final HttpClient client=HttpClient.newHttpClient();
    final JsonMapper json=JsonMapper.builder().build();
    User user;String token,deviceToken;
    record Response(int status,JsonNode body){}
    Response call(String method,String route,String auth,Object body)throws Exception {
        var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/v1"+route)).header("Content-Type","application/json").timeout(Duration.ofSeconds(20));
        if(auth!=null)request.header("Authorization","Bearer "+auth);
        request.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        var result=client.send(request.build(),HttpResponse.BodyHandlers.ofString());
        return new Response(result.statusCode(),result.body().isBlank()?json.nullNode():json.readTree(result.body()));
    }
    @BeforeEach void account()throws Exception {
        push.sent=0;push.fail=false;push.enabled=true;
        String password=UUID.randomUUID().toString();
        var company=companies.saveAndFlush(new Company("Push synthetic "+UUID.randomUUID()));
        user=users.saveAndFlush(new User(company,"Push synthetic",new EmailAddress(UUID.randomUUID()+"@example.test"),
            hashing.encode(password),List.of(roles.findByName(Roles.WORKER).orElseThrow())));
        var login=call("POST","/authentication/sign-in",null,Map.of("email",user.getEmail(),"password",password));
        assertEquals(200,login.status);token=login.body.get("token").asString();deviceToken="synthetic-device-"+UUID.randomUUID();
    }
    Notification notice(){return notifications.saveAndFlush(new Notification(user.getId().toString(),"Synthetic","Synthetic",user.getCompanyId()));}
    @Test void deviceRegistrationAndDeliveryRequireAnActiveSession()throws Exception {
        assertEquals(401,call("PUT","/notifications/push-device",null,Map.of("token",deviceToken)).status);
        assertEquals(204,call("PUT","/notifications/push-device",token,Map.of("token",deviceToken)).status);
        assertNotNull(devices.findByUserIdOrderByRegisteredAtDesc(user.getId()).getFirst().getSessionId());
        var notice=notice();delivery.deliver(notice.getId());
        assertEquals(1,push.sent);assertNotNull(notifications.findById(notice.getId()).orElseThrow().getPushCompletedAt());
        delivery.deliver(notice.getId());assertEquals(1,push.sent);
        assertEquals(204,call("POST","/authentication/sign-out",token,null).status);
        var later=notice();delivery.deliver(later.getId());assertEquals(1,push.sent);
        assertTrue(devices.findByUserIdOrderByRegisteredAtDesc(user.getId()).isEmpty());
    }
    @Test void revokedMembershipAndForeignCompanyNeverReceivePush()throws Exception {
        assertEquals(204,call("PUT","/notifications/push-device",token,Map.of("token",deviceToken)).status);
        var foreign=companies.saveAndFlush(new Company("Push foreign "+UUID.randomUUID()));
        var wrong=notifications.saveAndFlush(new Notification(user.getId().toString(),"Foreign","Synthetic",foreign.getId()));
        delivery.deliver(wrong.getId());assertEquals(0,push.sent);
        user.setMembershipActive(false);users.saveAndFlush(user);
        var revoked=notice();delivery.deliver(revoked.getId());assertEquals(0,push.sent);
    }
    @Test void failuresAreRetriedWithBackoffAndDoNotChangeReadStatus()throws Exception {
        assertEquals(204,call("PUT","/notifications/push-device",token,Map.of("token",deviceToken)).status);
        var notice=notice();push.fail=true;delivery.deliver(notice.getId());
        var failed=notifications.findById(notice.getId()).orElseThrow();
        assertEquals(1,failed.getPushAttempts());assertTrue(failed.getNextPushAt().isAfter(Instant.now()));assertNull(failed.getReadAt());
        delivery.deliver(notice.getId());assertEquals(1,notifications.findById(notice.getId()).orElseThrow().getPushAttempts());
        for(int attempt=0;attempt<4;attempt++){
            failed=notifications.findById(notice.getId()).orElseThrow();
            org.springframework.test.util.ReflectionTestUtils.setField(failed,"nextPushAt",Instant.now().minusSeconds(1));
            notifications.saveAndFlush(failed);delivery.deliver(notice.getId());
        }
        failed=notifications.findById(notice.getId()).orElseThrow();
        assertEquals(5,failed.getPushAttempts());assertNotNull(failed.getPushCompletedAt());assertNull(failed.getReadAt());
    }
    @Test void unregisterIsOwnedAndDisabledPushReportsUnavailable()throws Exception {
        assertEquals(204,call("PUT","/notifications/push-device",token,Map.of("token",deviceToken)).status);
        assertEquals(204,call("DELETE","/notifications/push-device",token,Map.of("token",deviceToken)).status);
        var notice=notice();delivery.deliver(notice.getId());assertEquals(0,push.sent);
        push.enabled=false;
        assertFalse(call("GET","/notifications/push-status",token,null).body.get("available").asBoolean());
        assertEquals(503,call("PUT","/notifications/push-device",token,Map.of("token",deviceToken)).status);
    }
}
