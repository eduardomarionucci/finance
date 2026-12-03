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
    @Value("${app.mail.provider:smtp}")
    private String provider = "smtp";
    @Value("${app.mail.brevo-api-key:}")
    private String brevoApiKey;
    @Value("${app.mail.from:}")
    private String configuredFrom;
    private final org.springframework.web.client.RestClient httpClient;

    public PasswordResetMailService(org.springframework.beans.factory.ObjectProvider<JavaMailSender> sender,
            @Value("${spring.mail.username:}") String from,
            @Value("${app.frontend-url:http://localhost:5174}") String frontendUrl,
            @Value("${app.mail.enabled:false}") boolean enabled) {
        this.sender = sender;
        this.from = from;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.enabled = enabled;
        var factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000); factory.setReadTimeout(10000);
        this.httpClient = org.springframework.web.client.RestClient.builder().requestFactory(factory).build();
    }

    public boolean isEnabled() { return enabled; }

    public void send(String email, String token) {
        var message = new SimpleMailMessage();
        message.setFrom(configuredFrom == null || configuredFrom.isBlank() ? from : configuredFrom);
        message.setTo(email);
        message.setSubject("Redefina sua senha — Controle Financeiro");
        // Fragment stays in the browser instead of being sent in HTTP request URLs.
        message.setText("Recebemos uma solicitação para redefinir sua senha.\n\n"
            + frontendUrl + "/reset-password#token=" + token
            + "\n\nEste link vale por 1 hora e pode ser usado uma única vez."
            + " Uma nova solicitação invalida o link anterior."
            + "\n\nSe você não solicitou a alteração, ignore este e-mail.");
        if ("brevo".equalsIgnoreCase(provider)) {
            if (brevoApiKey == null || brevoApiKey.isBlank() || message.getFrom() == null || message.getFrom().isBlank())
                throw new org.springframework.mail.MailSendException("Brevo não configurado.");
            try {
                httpClient
                    .post().uri("https://api.brevo.com/v3/smtp/email")
                    .header("api-key", brevoApiKey).contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .body(java.util.Map.of("sender", java.util.Map.of("email", message.getFrom(), "name", "Finance"),
                        "to", java.util.List.of(java.util.Map.of("email", email)), "subject", message.getSubject(), "textContent", message.getText()))
                    .retrieve().toBodilessEntity();
            } catch (org.springframework.web.client.RestClientException exception) {
                // Provider responses may contain recipient details: do not propagate or log their bodies.
                throw new org.springframework.mail.MailSendException("Não foi possível enviar o e-mail pelo Brevo.");
            }
            return;
        }
        if (!"smtp".equalsIgnoreCase(provider)) throw new org.springframework.mail.MailSendException("Provedor de e-mail inválido.");
        var client = sender.getIfAvailable();
        if (client == null) throw new org.springframework.mail.MailSendException("SMTP is not configured");
        client.send(message);
    }
}
