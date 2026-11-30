package ar.edu.utn.diplomatura.customerservice.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(example = "admin", allowableValues = {"admin", "user"}) @NotBlank String username,
        @Schema(example = "tu-contraseña-demo", format = "password") @NotBlank String password
) {
}
