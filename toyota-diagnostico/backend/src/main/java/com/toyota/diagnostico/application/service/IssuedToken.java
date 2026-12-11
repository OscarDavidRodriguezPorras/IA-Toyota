package com.toyota.diagnostico.application.service;

import java.time.Instant;

public record IssuedToken(String value, Instant expiresAt) {
}
