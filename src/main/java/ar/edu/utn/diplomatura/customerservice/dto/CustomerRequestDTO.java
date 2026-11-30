package ar.edu.utn.diplomatura.customerservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CustomerRequestDTO(
        @Schema(example = "Ana Pérez") @NotBlank @Size(max = 100) String name,
        @Schema(example = "DEMO-001") @NotBlank @Size(max = 30) String document,
        @Schema(example = "ana@example.test") @NotBlank @Email @Size(max = 254) String email,
        @Schema(example = "100.50") @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal balance
) {
}
