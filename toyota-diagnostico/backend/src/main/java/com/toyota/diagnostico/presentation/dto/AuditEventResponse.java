package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.AuditEvent;

import java.time.Instant;
import java.util.UUID;

public record AuditEventResponse(UUID id, UUID actorId, String role, String eventType, Instant timestampUtc,
                                 String correlationId, String payloadHash, String entityType, String entityId) {

    public static AuditEventResponse from(AuditEvent e) {
        return new AuditEventResponse(e.getId(), e.getActorId(), e.getRole(), e.getEventType(),
                e.getTimestampUtc(), e.getCorrelationId(), e.getPayloadHash(), e.getEntityType(), e.getEntityId());
    }
}
