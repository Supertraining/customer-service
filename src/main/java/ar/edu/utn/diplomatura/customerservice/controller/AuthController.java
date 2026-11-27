package ar.edu.utn.diplomatura.customerservice.controller;

import ar.edu.utn.diplomatura.customerservice.dto.LoginRequest;
import ar.edu.utn.diplomatura.customerservice.dto.LoginResponse;
import ar.edu.utn.diplomatura.customerservice.security.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService service;

    public AuthController(AuthService service) {
        this.service = service;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }
}
