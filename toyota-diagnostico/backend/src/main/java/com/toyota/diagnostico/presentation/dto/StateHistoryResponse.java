package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.CaseStateHistory;
import com.toyota.diagnostico.domain.model.CaseStatus;

import java.time.Instant;
import java.util.UUID;

public record StateHistoryResponse(CaseStatus fromStatus, CaseStatus toStatus, UUID actorId, String reason,
                                   Instant createdAt) {

    public static StateHistoryResponse from(CaseStateHistory h) {
        return new StateHistoryResponse(h.getFromStatus(), h.getToStatus(), h.getActorId(), h.getReason(),
                h.getCreatedAt());
    }
}
