package com.ifpr.backend.dto;

import java.time.LocalDateTime;

public record RegisterResponse(Long id, String name, String email, LocalDateTime createdAt,
        String accessToken, String token, UserResponse user) {
    public static RegisterResponse from(AuthResponse auth) {
        var user = auth.user();
        return new RegisterResponse(user.id(), user.name(), user.email(), user.createdAt(), auth.accessToken(), auth.accessToken(), user);
    }
}
