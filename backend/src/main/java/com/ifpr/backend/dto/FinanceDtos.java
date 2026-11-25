package com.ifpr.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import com.ifpr.backend.model.TipoTransacao;
import jakarta.validation.constraints.*;

public final class FinanceDtos {
    private FinanceDtos() {}

    public record WalletRequest(@NotBlank @Size(max = 100) String name, @Size(max = 500) String description) {}
    public record CategoryRequest(@NotBlank @Size(max = 80) String name, @NotNull TipoTransacao type) {}
    public record TransactionRequest(
        @NotBlank @Size(max = 255) String description,
        @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
        @NotNull TipoTransacao type, @NotNull LocalDate date,
        @NotNull Long walletId, @NotNull Long categoryId, @NotNull Boolean completed) {}

    public record WalletResponse(Long id, String name, boolean editable, String description, boolean owned) {}
    public record CategoryResponse(Long id, String name, TipoTransacao type, boolean owned) {}
    public record TransactionResponse(Long id, String description, BigDecimal amount,
        TipoTransacao type, LocalDate date, Long walletId, String walletName,
        Long categoryId, String categoryName, boolean completed, boolean editable) {}
}
