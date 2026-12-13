package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.AuditEvent;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.domain.model.WorkflowEventType;
import com.toyota.diagnostico.infrastructure.persistence.AuditQueryRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Set;

/** Consulta de auditoría para el Auditor de Seguridad. Solo lectura; cada consulta queda registrada. */
@Service
public class AuditQueryService {

    public static final Set<String> SORT_FIELDS = Set.of("timestampUtc", "eventType");

    private final AuditQueryRepository events;
    private final AccessGuard guard;
    private final AuditService audit;

    public AuditQueryService(AuditQueryRepository events, AccessGuard guard, AuditService audit) {
        this.events = events;
        this.guard = guard;
        this.audit = audit;
    }

    @Transactional
    public Page<AuditEvent> query(AuthUser actor, AuditFilter filter, Pageable pageable) {
        guard.requireRole(actor, "AUDIT_QUERY", Roles.AUDITOR_SEGURIDAD);
        Specification<AuditEvent> spec = (root, query, cb) -> cb.conjunction();
        if (notBlank(filter.eventType())) {
            String type = filter.eventType().trim();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("eventType"), type));
        }
        if (filter.actorId() != null) {
            var actorId = filter.actorId();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("actorId"), actorId));
        }
        if (notBlank(filter.entityType())) {
            String type = filter.entityType().trim();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityType"), type));
        }
        if (notBlank(filter.entityId())) {
            String id = filter.entityId().trim();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("entityId"), id));
        }
        if (notBlank(filter.correlationId())) {
            String correlation = filter.correlationId().trim();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("correlationId"), correlation));
        }
        if (filter.from() != null) {
            var from = filter.from();
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.<Instant>get("timestampUtc"), from));
        }
        if (filter.to() != null) {
            var to = filter.to();
            spec = spec.and((root, query, cb) -> cb.lessThanOrEqualTo(root.<Instant>get("timestampUtc"), to));
        }
        Page<AuditEvent> page = events.findAll(spec, pageable);
        audit.record(WorkflowEventType.AUDIT_QUERIED, actor, "AUDIT", null,
                "tipo=" + filter.eventType() + ";entidad=" + filter.entityType() + ";id=" + filter.entityId());
        return page;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }
}
