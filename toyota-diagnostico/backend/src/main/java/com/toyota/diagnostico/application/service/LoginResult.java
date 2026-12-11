package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.security.AuthUser;

import java.time.Instant;

public record LoginResult(String accessToken, Instant expiresAt, AuthUser user) {
}
