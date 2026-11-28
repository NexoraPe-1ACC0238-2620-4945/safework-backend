package com.nexorape.safework.service.iam.infrastructure.mail;

import com.nexorape.safework.service.iam.application.internal.outboundservices.mail.AccountMailSender;
import com.nexorape.safework.service.shared.application.errors.ApiException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
public class SmtpAccountMailSender implements AccountMailSender {
    private final ObjectProvider<JavaMailSender> senders;
    private final String from;
    private final boolean enabled;
    public SmtpAccountMailSender(ObjectProvider<JavaMailSender> senders,
            @Value("${safework.mail.from:}") String from,
            @Value("${safework.mail.enabled:false}") boolean enabled) {
        this.senders=senders;this.from=from;this.enabled=enabled;
    }
    public boolean available() { return enabled && !from.isBlank() && senders.getIfAvailable()!=null; }
    public void sendCode(String recipient,String code,boolean passwordReset) {
        if(!available()) throw unavailable();
        var message=new SimpleMailMessage();
        message.setFrom(from);message.setTo(recipient);
        message.setSubject(passwordReset?"SafeWork password reset":"Verify your SafeWork email");
        message.setText("Enter this code in SafeWork:\n\n"+code+"\n\nIt expires in 15 minutes and can be used once. "
            +"If you did not request it, ignore this email. Never share the code.");
        try { senders.getObject().send(message); }
        catch(org.springframework.mail.MailException ex) { throw unavailable(); }
    }
    private ApiException unavailable() { return new ApiException(503,"DELIVERY_UNAVAILABLE","Email delivery is temporarily unavailable."); }
}
