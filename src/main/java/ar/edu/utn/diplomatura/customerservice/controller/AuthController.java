package ar.edu.utn.diplomatura.customerservice.controller;

import ar.edu.utn.diplomatura.customerservice.dto.LoginRequest;
import ar.edu.utn.diplomatura.customerservice.dto.LoginResponse;
import ar.edu.utn.diplomatura.customerservice.exception.ErrorResponse;
import ar.edu.utn.diplomatura.customerservice.security.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@Tag(name = "Autenticación")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/login")
    @Operation(summary = "Iniciar sesión", description = "Devuelve un JWT válido durante 30 minutos.")
    @ApiResponse(responseCode = "200", description = "Token emitido", useReturnTypeSchema = true)
    @ApiResponse(responseCode = "400", description = "Datos de login inválidos",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "401", description = "Credenciales inválidas",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }
}
