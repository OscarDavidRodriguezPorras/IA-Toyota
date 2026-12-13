package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.ReopenRequest;
import com.toyota.diagnostico.domain.model.ReopenStatus;

import java.time.Instant;
import java.util.UUID;

public record ReopenRequestResponse(UUID id, UUID caseId, UUID requestedBy, String justification,
                                    ReopenStatus status, UUID decidedBy, String decisionNote,
                                    Instant createdAt, Instant decidedAt) {

    public static ReopenRequestResponse from(ReopenRequest r) {
        return new ReopenRequestResponse(r.getId(), r.getCaseId(), r.getRequestedBy(), r.getJustification(),
                r.getStatus(), r.getDecidedBy(), r.getDecisionNote(), r.getCreatedAt(), r.getDecidedAt());
    }
}
