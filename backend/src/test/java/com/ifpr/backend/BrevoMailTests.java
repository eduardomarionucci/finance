package com.ifpr.backend;

import com.ifpr.backend.service.PasswordResetMailService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class BrevoMailTests {
    @Test void sendsRecoveryByHttpsAndSanitizesProviderErrors() {
        @SuppressWarnings("unchecked")
        var smtp = (ObjectProvider<JavaMailSender>) mock(ObjectProvider.class);
        var service = new PasswordResetMailService(smtp, "", "https://finance.example", true);
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).build();
        ReflectionTestUtils.setField(service, "httpClient", builder.build());
        ReflectionTestUtils.setField(service, "provider", "brevo");
        ReflectionTestUtils.setField(service, "configuredFrom", "sender@example.com");
        ReflectionTestUtils.setField(service, "brevoApiKey", "test-only-key");
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
            .andExpect(method(org.springframework.http.HttpMethod.POST))
            .andExpect(header("api-key", "test-only-key"))
            .andExpect(jsonPath("$.sender.email").value("sender@example.com"))
            .andExpect(jsonPath("$.to[0].email").value("recipient@example.com"))
            .andExpect(jsonPath("$.textContent").value(org.hamcrest.Matchers.containsString("/reset-password#token=test-token")))
            .andRespond(withSuccess("{}", org.springframework.http.MediaType.APPLICATION_JSON));
        service.send("recipient@example.com", "test-token");
        server.verify(); server.reset();
        server.expect(requestTo("https://api.brevo.com/v3/smtp/email"))
            .andRespond(withStatus(org.springframework.http.HttpStatus.BAD_REQUEST).body("sensitive provider response"));
        var error = assertThrows(org.springframework.mail.MailSendException.class, () -> service.send("recipient@example.com", "test-token"));
        assertFalse(error.toString().contains("sensitive"));
        verifyNoInteractions(smtp);
        server.verify();
    }
}
