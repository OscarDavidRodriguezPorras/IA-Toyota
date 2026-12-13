package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.Feedback;

import java.time.Instant;
import java.util.UUID;

public record FeedbackResponse(UUID id, UUID caseId, int rating, boolean resolved, String proposedCorrection,
                               Instant createdAt) {

    public static FeedbackResponse from(Feedback f) {
        return new FeedbackResponse(f.getId(), f.getCaseId(), f.getRating(), f.isResolved(),
                f.getProposedCorrection(), f.getCreatedAt());
    }
}
