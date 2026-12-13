package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.CaseAssignment;

import java.time.Instant;
import java.util.UUID;

public record AssignmentResponse(UUID id, UUID caseId, UUID assigneeId, UUID assignedBy, boolean active,
                                 Instant createdAt) {

    public static AssignmentResponse from(CaseAssignment a) {
        return new AssignmentResponse(a.getId(), a.getCaseId(), a.getAssigneeId(), a.getAssignedBy(),
                a.isActive(), a.getCreatedAt());
    }
}
