package com.nexorape.safework.service.iam.application.internal.outboundservices.mail;
public interface AccountMailSender {
    boolean available();
    void sendCode(String recipient,String code,boolean passwordReset);
}
