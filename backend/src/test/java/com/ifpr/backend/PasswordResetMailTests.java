package com.ifpr.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifpr.backend.repository.PasswordResetTokenRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:reset-mail;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.show-sql=false", "app.mail.enabled=true",
    "spring.mail.username=sender@example.com", "app.frontend-url=http://localhost:5174"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
class PasswordResetMailTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PasswordResetTokenRepository tokens;
    @MockBean JavaMailSender sender;

    void register(String email) throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
            .content(json.writeValueAsString(Map.of("name", "Mail Test", "email", email, "password", "old-password-123"))))
            .andExpect(status().isCreated());
    }

    void forgot(String email) throws Exception {
        mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json")
            .content(json.writeValueAsString(Map.of("email", email))))
            .andExpect(status().isOk()).andExpect(jsonPath("debugToken").doesNotExist());
    }

    @Test void emailedLinkResetsPasswordWithoutExposingTokenInResponse() throws Exception {
        register("mail-success@example.com");
        forgot("mail-success@example.com");
        var captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(sender).send(captor.capture());
        var mail = captor.getValue();
        assertEquals("sender@example.com", mail.getFrom());
        assertArrayEquals(new String[]{"mail-success@example.com"}, mail.getTo());
        assertTrue(mail.getText().contains("http://localhost:5174/reset-password#token="));
        String token = mail.getText().split("#token=")[1].split("\\s")[0];
        mvc.perform(post("/api/v1/auth/reset-password").contentType("application/json")
            .content(json.writeValueAsString(Map.of("token", token, "newPassword", "new-password-123"))))
            .andExpect(status().isOk());
    }

    @Test void unknownAddressDoesNotSendEmail() throws Exception {
        forgot("unknown-mail@example.com");
        verifyNoInteractions(sender);
    }

    @Test void smtpFailureRollsBackTokenAndKeepsNeutralResponse() throws Exception {
        register("mail-failure@example.com");
        long count = tokens.count();
        doThrow(new MailSendException("SMTP unavailable")).when(sender).send(any(SimpleMailMessage.class));
        forgot("mail-failure@example.com");
        assertEquals(count, tokens.count());
    }
}
