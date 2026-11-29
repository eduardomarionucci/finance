package com.ifpr.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ifpr.backend.repository.PasswordResetTokenRepository;
import com.ifpr.backend.repository.UserRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
    "app.mail.enabled=false",
    "spring.datasource.url=jdbc:h2:mem:password-reset;MODE=MySQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.H2Dialect",
    "spring.jpa.show-sql=false"
})
@ActiveProfiles("dev")
@AutoConfigureMockMvc
@Transactional
class PasswordResetApiTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PasswordResetTokenRepository tokens;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired EntityManager em;
    static final String EMAIL = "recovery@test.local";

    @BeforeEach void register() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType("application/json")
            .content(json.writeValueAsString(Map.of("name", "Recovery Test", "email", EMAIL, "password", "old-password-123"))))
            .andExpect(status().isCreated());
    }

    String forgot(String email) throws Exception {
        return mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json")
            .content(json.writeValueAsString(Map.of("email", email))))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
            .andReturn().getResponse().getContentAsString();
    }

    String token() throws Exception { return json.readTree(forgot(EMAIL)).get("debugToken").asText(); }

    org.springframework.test.web.servlet.ResultActions reset(String token, String password) throws Exception {
        return mvc.perform(post("/api/v1/auth/reset-password").contentType("application/json")
            .content(json.writeValueAsString(Map.of("token", token, "newPassword", password))));
    }

    @Test void resetsPasswordAndConsumesToken() throws Exception {
        String token = token();
        var stored = tokens.findAll().getFirst();
        assertNotEquals(token, stored.getTokenHash());
        assertEquals(64, stored.getTokenHash().length());
        assertTrue(stored.getExpiresAt().isAfter(Instant.now().plusSeconds(3500)));
        assertTrue(stored.getExpiresAt().isBefore(Instant.now().plusSeconds(3601)));
        reset(token, "new-password-456").andExpect(status().isOk());
        em.flush(); em.clear();
        assertTrue(tokens.findAll().getFirst().isUsed());
        assertTrue(encoder.matches("new-password-456", users.findByEmail(EMAIL).orElseThrow().getPassword()));
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
            .content(json.writeValueAsString(Map.of("email", EMAIL, "password", "new-password-456"))))
            .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
            .content(json.writeValueAsString(Map.of("email", EMAIL, "password", "old-password-123"))))
            .andExpect(status().isUnauthorized());
        reset(token, "another-password-789").andExpect(status().isBadRequest());
    }

    @Test void returnsSameMessageAndShapeForUnknownEmail() throws Exception {
        var known = json.readTree(forgot(EMAIL));
        var unknown = json.readTree(forgot("unknown@test.local"));
        assertEquals(known.get("message"), unknown.get("message"));
        assertEquals(known.size(), unknown.size());
        assertEquals(1, tokens.count());
        reset(unknown.get("debugToken").asText(), "new-password-456").andExpect(status().isBadRequest());
    }

    @Test void rejectsExpiredAndInvalidTokens() throws Exception {
        String token = token();
        tokens.findAll().getFirst().setExpiresAt(Instant.now().minusSeconds(1));
        em.flush(); em.clear();
        reset(token, "new-password-456").andExpect(status().isBadRequest());
        reset("invalid-token", "new-password-456").andExpect(status().isBadRequest());
        assertTrue(encoder.matches("old-password-123", users.findByEmail(EMAIL).orElseThrow().getPassword()));
    }

    @Test void newRequestInvalidatesPreviousToken() throws Exception {
        String first = token();
        String second = token();
        em.flush(); em.clear();
        reset(first, "new-password-456").andExpect(status().isBadRequest());
        reset(second, "new-password-456").andExpect(status().isOk());
    }

    @Test void validatesInputWithoutConsumingToken() throws Exception {
        mvc.perform(post("/api/v1/auth/forgot-password").contentType("application/json").content("{\"email\":\"invalid\"}"))
            .andExpect(status().isBadRequest());
        String token = token();
        reset(token, "short").andExpect(status().isBadRequest());
        reset(token, "        ").andExpect(status().isBadRequest());
        reset("", "new-password-456").andExpect(status().isBadRequest());
        reset(token, "new-password-456").andExpect(status().isOk());
    }
}
