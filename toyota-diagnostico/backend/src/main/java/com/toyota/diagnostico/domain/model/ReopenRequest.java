package com.toyota.diagnostico.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "reopen_requests")
public class ReopenRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "case_id", nullable = false, updatable = false)
    private UUID caseId;

    @Column(name = "requested_by", nullable = false, updatable = false)
    private UUID requestedBy;

    @Column(nullable = false, updatable = false, length = 1000)
    private String justification;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ReopenStatus status = ReopenStatus.PENDIENTE;

    @Column(name = "decided_by")
    private UUID decidedBy;

    @Column(name = "decision_note", length = 1000)
    private String decisionNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "decided_at")
    private Instant decidedAt;

    protected ReopenRequest() {
    }

    public ReopenRequest(UUID caseId, UUID requestedBy, String justification) {
        this.caseId = caseId;
        this.requestedBy = requestedBy;
        this.justification = justification;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public void decide(ReopenStatus decision, UUID decider, String note) {
        this.status = decision;
        this.decidedBy = decider;
        this.decisionNote = note;
        this.decidedAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getCaseId() {
        return caseId;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public String getJustification() {
        return justification;
    }

    public ReopenStatus getStatus() {
        return status;
    }

    public UUID getDecidedBy() {
        return decidedBy;
    }

    public String getDecisionNote() {
        return decisionNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getDecidedAt() {
        return decidedAt;
    }
}
