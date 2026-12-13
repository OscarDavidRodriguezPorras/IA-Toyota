package com.toyota.diagnostico.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/** Responsable de una incidencia. A lo sumo una asignación activa por incidencia (índice único parcial). */
@Entity
@Table(name = "case_assignments")
public class CaseAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "case_id", nullable = false, updatable = false)
    private UUID caseId;

    @Column(name = "assignee_id", nullable = false, updatable = false)
    private UUID assigneeId;

    @Column(name = "assigned_by", nullable = false, updatable = false)
    private UUID assignedBy;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected CaseAssignment() {
    }

    public CaseAssignment(UUID caseId, UUID assigneeId, UUID assignedBy) {
        this.caseId = caseId;
        this.assigneeId = assigneeId;
        this.assignedBy = assignedBy;
    }

    @PrePersist
    void onCreate() {
        this.createdAt = Instant.now();
    }

    public UUID getId() {
        return id;
    }

    public UUID getCaseId() {
        return caseId;
    }

    public UUID getAssigneeId() {
        return assigneeId;
    }

    public UUID getAssignedBy() {
        return assignedBy;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
