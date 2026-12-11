package com.toyota.diagnostico.presentation.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresInSeconds, MeResponse user) {
}
