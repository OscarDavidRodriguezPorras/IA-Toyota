package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.AuditFilter;
import com.toyota.diagnostico.application.service.AuditQueryService;
import com.toyota.diagnostico.application.service.TraceabilityService;
import com.toyota.diagnostico.application.support.Paging;
import com.toyota.diagnostico.presentation.dto.AuditEventResponse;
import com.toyota.diagnostico.presentation.dto.PageResponse;
import com.toyota.diagnostico.presentation.dto.TraceabilityResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.UUID;

/** Solo lectura para el Auditor de Seguridad: no existe ninguna operación de escritura ni de borrado. */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "Auditoría y trazabilidad")
public class AuditController {

    private final AuditQueryService auditQuery;
    private final TraceabilityService traceability;

    public AuditController(AuditQueryService auditQuery, TraceabilityService traceability) {
        this.auditQuery = auditQuery;
        this.traceability = traceability;
    }

    @GetMapping("/audit-events")
    public PageResponse<AuditEventResponse> events(
            @AuthenticationPrincipal AuthUser actor,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) UUID actorId,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) String correlationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            @RequestParam(required = false) String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        var pageable = Paging.of(page, size, sortBy, direction, AuditQueryService.SORT_FIELDS, "timestampUtc");
        var filter = new AuditFilter(eventType, actorId, entityType, entityId, correlationId, from, to);
        return PageResponse.from(auditQuery.query(actor, filter, pageable), AuditEventResponse::from);
    }

    @GetMapping("/traceability/cases/{caseId}")
    public TraceabilityResponse caseTrace(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID caseId) {
        return TraceabilityResponse.from(traceability.ofCase(actor, caseId));
    }
}
