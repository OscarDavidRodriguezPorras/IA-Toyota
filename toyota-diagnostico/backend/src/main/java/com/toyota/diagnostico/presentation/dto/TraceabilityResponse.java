package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.application.service.TraceabilityView;
import com.toyota.diagnostico.domain.model.CaseStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** El auditor ve el recorrido del caso; de los dictámenes solo ve quién y cuándo, no el contenido. */
public record TraceabilityResponse(UUID caseId, String publicCode, CaseStatus status,
                                   List<StateHistoryResponse> history, List<OpinionMetadata> opinions,
                                   List<ReopenRequestResponse> reopenRequests, List<AuditEventResponse> auditEvents) {

    public record OpinionMetadata(UUID id, UUID authorId, Instant createdAt) {
    }

    public static TraceabilityResponse from(TraceabilityView view) {
        var c = view.technicalCase();
        return new TraceabilityResponse(c.getId(), c.getPublicCode(), c.getStatus(),
                view.history().stream().map(StateHistoryResponse::from).toList(),
                view.opinions().stream().map(o -> new OpinionMetadata(o.getId(), o.getAuthorId(), o.getCreatedAt())).toList(),
                view.reopenRequests().stream().map(ReopenRequestResponse::from).toList(),
                view.auditEvents().stream().map(AuditEventResponse::from).toList());
    }
}
