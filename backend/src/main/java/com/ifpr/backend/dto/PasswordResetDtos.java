package com.ifpr.backend.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.*;

public final class PasswordResetDtos {
    private PasswordResetDtos() {}
    public record ForgotRequest(
        @NotBlank(message = "Informe seu e-mail.") @Email(message = "Informe um e-mail válido.")
        @Size(max = 255) String email) {}
    public record ResetRequest(
        @NotBlank(message = "Informe o token de recuperação.") @Size(max = 128) String token,
        @NotBlank(message = "Informe a nova senha.")
        @Size(min = 8, max = 100, message = "A senha deve ter entre 8 e 100 caracteres.") String newPassword) {}
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ForgotResponse(String message, String debugToken) {}
}
