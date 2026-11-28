package com.nexorape.safework.service;

import com.nexorape.safework.service.iam.application.internal.outboundservices.mail.AccountMailSender;
import com.nexorape.safework.service.iam.infrastructure.persistence.jpa.repositories.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.*;
import org.springframework.test.context.ContextConfiguration;
import org.junit.jupiter.api.*;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ContextConfiguration(initializers=LocalTestDatabaseGuard.class)
@Import(AccountSecurityHttpTests.MailConfiguration.class)
@org.springframework.test.annotation.DirtiesContext
class AccountSecurityHttpTests {
    @TestConfiguration static class MailConfiguration {
        @Bean @Primary RecordingMail mail() { return new RecordingMail(); }
    }
    static class RecordingMail implements AccountMailSender {
        boolean enabled=true;
        final Map<String,String> codes=new ConcurrentHashMap<>();
        public boolean available() { return enabled; }
        public void sendCode(String email,String code,boolean reset) { codes.put(email+":"+reset,code); }
    }
    @LocalServerPort int port;
    @Autowired RecordingMail mail;
    @Autowired AccountChallengeRepository challenges;
    @Autowired UserRepository users;
    final HttpClient client=HttpClient.newHttpClient();
    final JsonMapper json=JsonMapper.builder().build();
    record Response(int status,JsonNode body) {}
    record Account(String email,String password,long id,String token) {}
    Response call(String method,String path,String token,Object body) throws Exception {
        var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/v1"+path))
            .timeout(Duration.ofSeconds(20)).header("Content-Type","application/json");
        if(token!=null)request.header("Authorization","Bearer "+token);
        request.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
        var response=client.send(request.build(),HttpResponse.BodyHandlers.ofString());
        return new Response(response.statusCode(),response.body().isBlank()?json.nullNode():json.readTree(response.body()));
    }
    Account account() throws Exception {
        String email=UUID.randomUUID()+"@example.test",password=UUID.randomUUID().toString();
        var created=call("POST","/authentication/sign-up",null,Map.of("fullName","Synthetic","emailAddress",email,"password",password));
        assertEquals(201,created.status);
        var login=call("POST","/authentication/sign-in",null,Map.of("email",email,"password",password));
        assertEquals(200,login.status);
        return new Account(email,password,created.body.get("id").asLong(),login.body.get("token").asString());
    }
    @BeforeEach void ready(){ mail.enabled=true;mail.codes.clear(); }

    @Test void resetCodesAreSingleUseDoNotDiscloseAccountsAndInvalidateEverySession() throws Exception {
        var a=account();
        var another=call("POST","/authentication/sign-in",null,Map.of("email",a.email,"password",a.password));
        var known=call("POST","/authentication/password-reset/request",null,Map.of("emailAddress",a.email));
        var unknown=call("POST","/authentication/password-reset/request",null,Map.of("emailAddress",UUID.randomUUID()+"@example.test"));
        assertEquals(202,known.status);assertEquals(known.status,unknown.status);assertEquals(known.body,unknown.body);
        String code=mail.codes.get(a.email+":true");assertNotNull(code);
        assertNotEquals(code,challenges.findById(a.id+":RESET").orElseThrow().getTokenHash());
        assertEquals(202,call("POST","/authentication/password-reset/request",null,Map.of("emailAddress",a.email)).status);
        assertEquals(code,mail.codes.get(a.email+":true"),"A rapid resend must not rotate the code.");
        String changed=UUID.randomUUID().toString();
        assertEquals(400,call("POST","/authentication/password-reset/confirm",null,
            Map.of("emailAddress",a.email,"code","A".repeat(43),"password",changed)).status);
        assertEquals(400,call("POST","/authentication/password-reset/confirm",null,
            Map.of("emailAddress",a.email,"code",code,"password","short")).status);
        assertEquals(204,call("POST","/authentication/password-reset/confirm",null,
            Map.of("emailAddress",a.email,"code",code,"password",changed)).status);
        assertEquals(401,call("GET","/users/me",a.token,null).status);
        assertEquals(401,call("GET","/users/me",another.body.get("token").asString(),null).status);
        assertEquals(400,call("POST","/authentication/password-reset/confirm",null,
            Map.of("emailAddress",a.email,"code",code,"password",changed)).status);
        assertEquals(401,call("POST","/authentication/sign-in",null,Map.of("email",a.email,"password",a.password)).status);
        assertEquals(200,call("POST","/authentication/sign-in",null,Map.of("email",a.email,"password",changed)).status);
    }

    @Test void verificationIsAccountAndPurposeBoundWithoutChangingMembershipOrBearerLogin() throws Exception {
        var a=account();var other=account();
        var before=call("GET","/users/me/email-verification",a.token,null);
        assertEquals(200,before.status);assertFalse(before.body.get("verified").asBoolean());
        assertEquals(202,call("POST","/authentication/password-reset/request",null,Map.of("emailAddress",a.email)).status);
        assertEquals(400,call("POST","/users/me/email-verification/confirm",a.token,
            Map.of("code",mail.codes.get(a.email+":true"))).status);
        assertEquals(202,call("POST","/users/me/email-verification/request",a.token,null).status);
        String code=mail.codes.get(a.email+":false");
        assertEquals(400,call("POST","/users/me/email-verification/confirm",other.token,Map.of("code",code)).status);
        var verified=call("POST","/users/me/email-verification/confirm",a.token,Map.of("code",code));
        assertEquals(200,verified.status);assertTrue(verified.body.get("verified").asBoolean());
        assertEquals(400,call("POST","/users/me/email-verification/confirm",a.token,Map.of("code",code)).status);
        assertTrue(call("GET","/users/me/email-verification",a.token,null).body.get("verified").asBoolean());
        var profile=call("GET","/users/me",a.token,null);
        assertEquals(200,profile.status);assertEquals("UNASSIGNED",profile.body.get("membershipStatus").asString());
        assertEquals("WORKER",profile.body.get("roles").get(0).asString());
    }

    @Test void expiredCodesFailAndMissingDeliveryNeverReportsSuccess() throws Exception {
        var a=account();
        assertEquals(202,call("POST","/authentication/password-reset/request",null,Map.of("emailAddress",a.email)).status);
        String code=mail.codes.get(a.email+":true");
        var challenge=challenges.findById(a.id+":RESET").orElseThrow();
        org.springframework.test.util.ReflectionTestUtils.setField(challenge,"expiresAt",Instant.now().minusSeconds(1));
        challenges.saveAndFlush(challenge);
        assertEquals(400,call("POST","/authentication/password-reset/confirm",null,
            Map.of("emailAddress",a.email,"code",code,"password",UUID.randomUUID().toString())).status);
        mail.enabled=false;
        assertEquals(503,call("POST","/authentication/password-reset/request",null,Map.of("emailAddress",a.email)).status);
        assertEquals(503,call("POST","/authentication/password-reset/request",null,Map.of("emailAddress","missing@example.test")).status);
        assertFalse(call("GET","/users/me/email-verification",a.token,null).body.get("emailDeliveryAvailable").asBoolean());
    }
}
