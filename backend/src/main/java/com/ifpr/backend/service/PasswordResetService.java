package com.ifpr.backend.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;
import com.ifpr.backend.dto.PasswordResetDtos.ForgotResponse;
import com.ifpr.backend.exceptions.InvalidResetTokenException;
import com.ifpr.backend.model.PasswordResetToken;
import com.ifpr.backend.repository.PasswordResetTokenRepository;
import com.ifpr.backend.repository.UserRepository;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {
    private static final String MESSAGE = "Se este e-mail estiver cadastrado, você receberá as instruções em breve.";
    private final SecureRandom random = new SecureRandom();
    private final PasswordResetTokenRepository tokens;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Environment environment;
    private final PasswordResetMailService mail;

    public PasswordResetService(PasswordResetTokenRepository tokens, UserRepository users,
            PasswordEncoder encoder, Environment environment, PasswordResetMailService mail) {
        this.tokens = tokens;
        this.users = users;
        this.encoder = encoder;
        this.environment = environment;
        this.mail = mail;
    }

    @Transactional
    public ForgotResponse forgot(String email) {
        // Only an explicitly selected local dev profile can disclose a test token.
        boolean debug = !mail.isEnabled() && environment.acceptsProfiles(Profiles.of("dev"))
            && !environment.acceptsProfiles(Profiles.of("prod", "production"));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        users.findByEmail(email.trim()).ifPresent(found -> {
            var user = users.findForPasswordReset(found.getId()).orElseThrow();
            tokens.findByUserIdAndUsedFalse(user.getId()).forEach(token -> token.setUsed(true));
            PasswordResetToken token = new PasswordResetToken();
            token.setUser(user);
            token.setTokenHash(hash(rawToken));
            token.setExpiresAt(Instant.now().plus(1, ChronoUnit.HOURS));
            tokens.save(token);
            if (mail.isEnabled()) {
                try {
                    mail.send(user.getEmail(), rawToken);
                } catch (org.springframework.mail.MailException exception) {
                    // Keep the neutral response and preserve prior tokens if delivery fails.
                    org.springframework.transaction.interceptor.TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
                    org.slf4j.LoggerFactory.getLogger(PasswordResetService.class)
                        .warn("Password recovery email delivery failed. Check SMTP configuration ({}).", exception.getClass().getSimpleName());
                }
            }
        });
        // Same response shape for unknown emails; their random token cannot reset any account.
        return new ForgotResponse(MESSAGE, debug ? rawToken : null);
    }

    @Transactional
    public void reset(String rawToken, String newPassword) {
        var found = tokens.findByTokenHash(hash(rawToken)).orElseThrow(InvalidResetTokenException::new);
        // Lock the user to serialize reset requests (including different tokens for the same account).
        var user = users.findForPasswordReset(found.getUser().getId()).orElseThrow(InvalidResetTokenException::new);
        // Refresh after acquiring the lock: another request may already have consumed this token.
        entityManager.refresh(found, jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
        if (found.isUsed() || !found.getExpiresAt().isAfter(Instant.now())) throw new InvalidResetTokenException();
        user.setPassword(encoder.encode(newPassword));
        found.setUsed(true);
    }

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager entityManager;

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
