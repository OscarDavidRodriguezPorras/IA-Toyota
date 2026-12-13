package com.toyota.diagnostico.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Immutable
@Table(name = "feedback")
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "case_id", nullable = false)
    private UUID caseId;

    @Column(name = "author_id", nullable = false)
    private UUID authorId;

    @Column(nullable = false)
    private short rating;

    @Column(nullable = false)
    private boolean resolved;

    @Column(name = "proposed_correction", length = 2000)
    private String proposedCorrection;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Feedback() {
    }

    public Feedback(UUID caseId, UUID authorId, short rating, boolean resolved, String proposedCorrection) {
        this.caseId = caseId;
        this.authorId = authorId;
        this.rating = rating;
        this.resolved = resolved;
        this.proposedCorrection = proposedCorrection;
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

    public UUID getAuthorId() {
        return authorId;
    }

    public short getRating() {
        return rating;
    }

    public boolean isResolved() {
        return resolved;
    }

    public String getProposedCorrection() {
        return proposedCorrection;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
