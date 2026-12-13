package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.domain.model.AuditEvent;
import com.toyota.diagnostico.domain.model.CaseStateHistory;
import com.toyota.diagnostico.domain.model.ReopenRequest;
import com.toyota.diagnostico.domain.model.TechnicalCase;
import com.toyota.diagnostico.domain.model.TechnicalOpinion;

import java.util.List;

public record TraceabilityView(TechnicalCase technicalCase, List<CaseStateHistory> history,
                               List<TechnicalOpinion> opinions, List<ReopenRequest> reopenRequests,
                               List<AuditEvent> auditEvents) {
}
