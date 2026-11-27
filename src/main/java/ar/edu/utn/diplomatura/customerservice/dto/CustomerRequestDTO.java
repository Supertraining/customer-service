package ar.edu.utn.diplomatura.customerservice.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CustomerRequestDTO(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 30) String document,
        @NotBlank @Email @Size(max = 254) String email,
        @NotNull @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal balance
) {
}
