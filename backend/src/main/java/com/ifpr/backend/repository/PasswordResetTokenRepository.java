package com.ifpr.backend.repository;

import java.util.Optional;
import com.ifpr.backend.model.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
    Optional<PasswordResetToken> findByTokenHash(String tokenHash);
    java.util.List<PasswordResetToken> findByUserIdAndUsedFalse(Long userId);
}
