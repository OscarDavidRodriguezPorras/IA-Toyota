package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.DocumentVersion;

import java.time.Instant;
import java.util.UUID;

public record DocumentVersionResponse(UUID id, int version, String changeNote, UUID createdBy, Instant createdAt) {

    public static DocumentVersionResponse from(DocumentVersion v) {
        return new DocumentVersionResponse(v.getId(), v.getVersion(), v.getChangeNote(), v.getCreatedBy(),
                v.getCreatedAt());
    }
}
