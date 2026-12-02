package com.ifpr.backend.dto;

public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {
    // Compatibility with the initial frontend; new clients use accessToken.
    @com.fasterxml.jackson.annotation.JsonProperty("token")
    public String token() { return accessToken; }
}
