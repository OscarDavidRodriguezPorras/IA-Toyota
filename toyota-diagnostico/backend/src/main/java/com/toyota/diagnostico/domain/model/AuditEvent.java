package com.toyota.diagnostico.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "audit_events")
public class AuditEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "actor_id")
    private UUID actorId;

    @Column(length = 200)
    private String role;

    @Column(name = "event_type", nullable = false, length = 80)
    private String eventType;

    @Column(name = "timestamp_utc", nullable = false)
    private Instant timestampUtc;

    @Column(name = "correlation_id", nullable = false, length = 64)
    private String correlationId;

    @Column(name = "payload_hash", nullable = false, length = 64)
    private String payloadHash;

    @Column(name = "entity_type", length = 60)
    private String entityType;

    @Column(name = "entity_id", length = 64)
    private String entityId;

    protected AuditEvent() {
    }

    public AuditEvent(UUID actorId, String role, String eventType, String correlationId,
                      String payloadHash, String entityType, String entityId) {
        this.actorId = actorId;
        this.role = role;
        this.eventType = eventType;
        this.timestampUtc = Instant.now();
        this.correlationId = correlationId;
        this.payloadHash = payloadHash;
        this.entityType = entityType;
        this.entityId = entityId;
    }

    public UUID getId() {
        return id;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getRole() {
        return role;
    }

    public String getEventType() {
        return eventType;
    }

    public Instant getTimestampUtc() {
        return timestampUtc;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }
}
