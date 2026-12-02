package com.ifpr.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class PerfilDtos {
    private PerfilDtos() {}
    public record Request(Long id, @NotBlank @Size(max = 255) String description) {}
    public record Response(Long id, String description) {
        public static Response from(com.ifpr.backend.model.Perfil entity) { return new Response(entity.getId(), entity.getDescription()); }
    }
}
