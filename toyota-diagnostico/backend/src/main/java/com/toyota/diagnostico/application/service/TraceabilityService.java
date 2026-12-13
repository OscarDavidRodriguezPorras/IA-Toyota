package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.NotFoundException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.AuditEvent;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.domain.model.TechnicalCase;
import com.toyota.diagnostico.domain.model.WorkflowEventType;
import com.toyota.diagnostico.infrastructure.persistence.AuditQueryRepository;
import com.toyota.diagnostico.infrastructure.persistence.CaseStateHistoryRepository;
import com.toyota.diagnostico.infrastructure.persistence.ReopenRequestRepository;
import com.toyota.diagnostico.infrastructure.persistence.TechnicalCaseRepository;
import com.toyota.diagnostico.infrastructure.persistence.TechnicalOpinionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/** Trazabilidad completa de una incidencia para el Auditor de Seguridad (solo lectura). */
@Service
public class TraceabilityService {

    private static final int MAX_EVENTS = 500;

    private final TechnicalCaseRepository cases;
    private final CaseStateHistoryRepository history;
    private final TechnicalOpinionRepository opinions;
    private final ReopenRequestRepository reopens;
    private final AuditQueryRepository events;
    private final AccessGuard guard;
    private final AuditService audit;

    public TraceabilityService(TechnicalCaseRepository cases, CaseStateHistoryRepository history,
                               TechnicalOpinionRepository opinions, ReopenRequestRepository reopens,
                               AuditQueryRepository events, AccessGuard guard, AuditService audit) {
        this.cases = cases;
        this.history = history;
        this.opinions = opinions;
        this.reopens = reopens;
        this.events = events;
        this.guard = guard;
        this.audit = audit;
    }

    @Transactional
    public TraceabilityView ofCase(AuthUser actor, UUID caseId) {
        guard.requireRole(actor, "TRACEABILITY_READ", Roles.AUDITOR_SEGURIDAD);
        TechnicalCase c = cases.findById(caseId).orElseThrow(() -> new NotFoundException("Incidencia no encontrada"));
        String id = caseId.toString();
        Specification<AuditEvent> spec = (root, query, cb) -> cb.and(
                cb.equal(root.get("entityType"), "CASE"), cb.equal(root.get("entityId"), id));
        List<AuditEvent> auditEvents = events.findAll(spec,
                PageRequest.of(0, MAX_EVENTS, Sort.by(Sort.Direction.ASC, "timestampUtc"))).getContent();
        audit.record(WorkflowEventType.CASE_TRACE_VIEWED, actor, "CASE", id, "codigo=" + c.getPublicCode());
        return new TraceabilityView(c, history.findByCaseIdOrderByCreatedAtAsc(caseId),
                opinions.findByCaseIdOrderByCreatedAtAsc(caseId), reopens.findByCaseIdOrderByCreatedAtAsc(caseId),
                auditEvents);
    }
}
