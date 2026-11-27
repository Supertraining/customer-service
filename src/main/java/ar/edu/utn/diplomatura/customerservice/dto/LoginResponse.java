package ar.edu.utn.diplomatura.customerservice.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresIn) {
}
