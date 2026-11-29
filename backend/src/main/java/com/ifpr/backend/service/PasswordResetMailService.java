package com.ifpr.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class PasswordResetMailService {
    private final org.springframework.beans.factory.ObjectProvider<JavaMailSender> sender;
    private final String from;
    private final String frontendUrl;
    private final boolean enabled;

    public PasswordResetMailService(org.springframework.beans.factory.ObjectProvider<JavaMailSender> sender,
            @Value("${spring.mail.username:}") String from,
            @Value("${app.frontend-url:http://localhost:5174}") String frontendUrl,
            @Value("${app.mail.enabled:false}") boolean enabled) {
        this.sender = sender;
        this.from = from;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.enabled = enabled;
    }

    public boolean isEnabled() { return enabled; }

    public void send(String email, String token) {
        var message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("Redefina sua senha — Controle Financeiro");
        // Fragment stays in the browser instead of being sent in HTTP request URLs.
        message.setText("Recebemos uma solicitação para redefinir sua senha.\n\n"
            + frontendUrl + "/reset-password#token=" + token
            + "\n\nEste link vale por 1 hora e pode ser usado uma única vez."
            + " Uma nova solicitação invalida o link anterior."
            + "\n\nSe você não solicitou a alteração, ignore este e-mail.");
        var client = sender.getIfAvailable();
        if (client == null) throw new org.springframework.mail.MailSendException("SMTP is not configured");
        client.send(message);
    }
}
