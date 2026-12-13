package com.toyota.diagnostico.application.service;

import java.time.Instant;
import java.util.UUID;

public record AuditFilter(String eventType, UUID actorId, String entityType, String entityId,
                          String correlationId, Instant from, Instant to) {
}
