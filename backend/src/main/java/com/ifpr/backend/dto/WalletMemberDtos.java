package com.ifpr.backend.dto;

import com.ifpr.backend.model.PapelCarteira;
import jakarta.validation.constraints.*;

public final class WalletMemberDtos {
    private WalletMemberDtos() {}
    public record AddMember(@NotBlank @Email @Size(max = 255) String email, @NotNull PapelCarteira role) {}
    public record ChangeRole(@NotNull PapelCarteira role) {}
    public record Member(Long userId, String name, String email, PapelCarteira role) {}
}
