package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.TechnicalOpinion;

import java.time.Instant;
import java.util.UUID;

public record OpinionResponse(UUID id, UUID caseId, UUID authorId, String content, Instant createdAt) {

    public static OpinionResponse from(TechnicalOpinion o) {
        return new OpinionResponse(o.getId(), o.getCaseId(), o.getAuthorId(), o.getContent(), o.getCreatedAt());
    }
}
