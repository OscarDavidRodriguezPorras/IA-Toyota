package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import com.toyota.diagnostico.application.exception.InvalidRequestException;
import com.toyota.diagnostico.application.exception.NotFoundException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.CaseAssignment;
import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.ReopenRequest;
import com.toyota.diagnostico.domain.model.ReopenStatus;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.domain.model.TechnicalCase;
import com.toyota.diagnostico.domain.model.TechnicalOpinion;
import com.toyota.diagnostico.domain.model.User;
import com.toyota.diagnostico.domain.model.WorkflowEventType;
import com.toyota.diagnostico.infrastructure.persistence.AttachmentRepository;
import com.toyota.diagnostico.infrastructure.persistence.CaseAssignmentRepository;
import com.toyota.diagnostico.infrastructure.persistence.CaseHistoryQueryRepository;
import com.toyota.diagnostico.infrastructure.persistence.CaseStateHistoryRepository;
import com.toyota.diagnostico.infrastructure.persistence.ReopenRequestRepository;
import com.toyota.diagnostico.infrastructure.persistence.TechnicalCaseRepository;
import com.toyota.diagnostico.infrastructure.persistence.TechnicalOpinionRepository;
import com.toyota.diagnostico.infrastructure.persistence.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Flujo de revisión técnica sobre la máquina de estados: revisión, dictamen, resolución, cierre,
 * reapertura y reasignación. Cada operación bloquea la incidencia, valida rol y alcance, y cambia
 * el estado únicamente a través de {@link CaseTransitionService}.
 */
@Service
public class CaseWorkflowService {

    private static final String NO_OPINION =
            "Se requiere un dictamen técnico registrado durante la revisión vigente del caso";
    private static final Set<CaseStatus> REASSIGNABLE =
            EnumSet.of(CaseStatus.ESCALADO, CaseStatus.EN_REVISION, CaseStatus.RESUELTO);

    private final TechnicalCaseRepository cases;
    private final CaseStateHistoryRepository history;
    private final CaseHistoryQueryRepository historyQuery;
    private final AttachmentRepository attachments;
    private final TechnicalOpinionRepository opinions;
    private final ReopenRequestRepository reopens;
    private final CaseAssignmentRepository assignments;
    private final UserRepository users;
    private final AccessGuard guard;
    private final CaseAccess access;
    private final CaseTransitionService transitions;
    private final AuditService audit;

    public CaseWorkflowService(TechnicalCaseRepository cases, CaseStateHistoryRepository history,
                               CaseHistoryQueryRepository historyQuery, AttachmentRepository attachments,
                               TechnicalOpinionRepository opinions, ReopenRequestRepository reopens,
                               CaseAssignmentRepository assignments, UserRepository users,
                               AccessGuard guard, CaseAccess access, CaseTransitionService transitions,
                               AuditService audit) {
        this.cases = cases;
        this.history = history;
        this.historyQuery = historyQuery;
        this.attachments = attachments;
        this.opinions = opinions;
        this.reopens = reopens;
        this.assignments = assignments;
        this.users = users;
        this.guard = guard;
        this.access = access;
        this.transitions = transitions;
        this.audit = audit;
    }

    // ------------------------------------------------------------------ revisión

    @Transactional
    public CaseDetail startReview(AuthUser actor, UUID id, String reason) {
        guard.requireRole(actor, "CASE_REVIEW_START", Roles.ESPECIALISTA_TECNICO);
        TechnicalCase c = lock(id);
        access.requireVisible(actor, c, "CASE_REVIEW_START");
        var active = assignments.findByCaseIdAndActiveTrue(id);
        requireAssignee(active.orElse(null), actor);
        String why = reason == null || reason.isBlank() ? "Revisión técnica iniciada" : reason;
        transitions.apply(c, CaseStatus.EN_REVISION, actor, why, WorkflowEventType.CASE_REVIEW_STARTED);
        if (active.isEmpty()) {
            assignments.save(new CaseAssignment(id, actor.id(), actor.id()));
        }
        return detailOf(c);
    }

    @Transactional
    public TechnicalOpinion registerOpinion(AuthUser actor, UUID id, String content) {
        guard.requireRole(actor, "OPINION_REGISTER", Roles.ESPECIALISTA_TECNICO);
        TechnicalCase c = lock(id);
        access.requireVisible(actor, c, "OPINION_REGISTER");
        if (c.getStatus() != CaseStatus.EN_REVISION) {
            throw new ConflictException("Solo se puede registrar un dictamen mientras el caso está en revisión");
        }
        requireAssignee(assignments.findByCaseIdAndActiveTrue(id).orElse(null), actor);
        String text = content == null ? "" : content.trim();
        if (text.length() < 20 || text.length() > 4000) {
            throw new InvalidRequestException("El dictamen debe tener entre 20 y 4000 caracteres");
        }
        TechnicalOpinion saved = opinions.save(new TechnicalOpinion(id, actor.id(), text));
        audit.record(WorkflowEventType.OPINION_REGISTERED, actor, "CASE", id.toString(),
                "codigo=" + c.getPublicCode());
        return saved;
    }

    @Transactional
    public CaseDetail resolve(AuthUser actor, UUID id, String reason) {
        guard.requireRole(actor, "CASE_RESOLVE", Roles.ESPECIALISTA_TECNICO);
        TechnicalCase c = lock(id);
        access.requireVisible(actor, c, "CASE_RESOLVE");
        requireAssignee(assignments.findByCaseIdAndActiveTrue(id).orElse(null), actor);
        if (c.getStatus() == CaseStatus.EN_REVISION && !hasOpinionInCurrentReview(id)) {
            throw new ConflictException(NO_OPINION);
        }
        transitions.apply(c, CaseStatus.RESUELTO, actor, reason, WorkflowEventType.CASE_RESOLVED);
        return detailOf(c);
    }

    /** El cierre exige un dictamen técnico registrado en la revisión vigente. */
    @Transactional
    public CaseDetail close(AuthUser actor, UUID id, String reason) {
        guard.requireRole(actor, "CASE_CLOSE", Roles.ESPECIALISTA_TECNICO);
        TechnicalCase c = lock(id);
        access.requireVisible(actor, c, "CASE_CLOSE");
        requireAssignee(assignments.findByCaseIdAndActiveTrue(id).orElse(null), actor);
        if (c.getStatus() == CaseStatus.RESUELTO && !hasOpinionInCurrentReview(id)) {
            throw new ConflictException(NO_OPINION);
        }
        transitions.apply(c, CaseStatus.CERRADO, actor, reason, WorkflowEventType.CASE_CLOSED);
        return detailOf(c);
    }

    // ------------------------------------------------------------------ reapertura

    @Transactional
    public ReopenRequest requestReopen(AuthUser actor, UUID id, String justification) {
        guard.requireRole(actor, "REOPEN_REQUEST", Roles.ESPECIALISTA_TECNICO);
        TechnicalCase c = lock(id);
        access.requireVisible(actor, c, "REOPEN_REQUEST");
        if (c.getStatus() != CaseStatus.RESUELTO && c.getStatus() != CaseStatus.CERRADO) {
            throw new ConflictException("Solo se puede solicitar la reapertura de un caso resuelto o cerrado");
        }
        String text = justification == null ? "" : justification.trim();
        if (text.length() < 20 || text.length() > 1000) {
            throw new InvalidRequestException("La justificación debe tener entre 20 y 1000 caracteres");
        }
        if (reopens.existsByCaseIdAndStatus(id, ReopenStatus.PENDIENTE)) {
            throw new ConflictException("Ya existe una solicitud de reapertura pendiente para este caso");
        }
        ReopenRequest saved = reopens.save(new ReopenRequest(id, actor.id(), text));
        audit.record(WorkflowEventType.REOPEN_REQUESTED, actor, "CASE", id.toString(),
                "codigo=" + c.getPublicCode());
        return saved;
    }

    @Transactional
    public ReopenRequest decideReopen(AuthUser actor, UUID id, UUID requestId, boolean approve, String note) {
        guard.requireRole(actor, "REOPEN_DECIDE", Roles.SUPERVISOR_PLANTA);
        TechnicalCase c = lock(id);
        access.requireVisible(actor, c, "REOPEN_DECIDE");
        ReopenRequest request = reopens.findByIdAndCaseId(requestId, id)
                .orElseThrow(() -> new NotFoundException("Solicitud de reapertura no encontrada"));
        if (request.getStatus() != ReopenStatus.PENDIENTE) {
            throw new ConflictException("La solicitud ya fue resuelta");
        }
        if (request.getRequestedBy().equals(actor.id())) {
            throw new ConflictException("No puede decidir su propia solicitud");
        }
        String cleanNote = note == null || note.isBlank() ? null : note.trim();
        if (!approve && (cleanNote == null || cleanNote.length() < 10)) {
            throw new InvalidRequestException("Para rechazar se requiere un motivo de al menos 10 caracteres");
        }
        if (approve) {
            String reason = "Reapertura aprobada: " + request.getJustification();
            transitions.apply(c, CaseStatus.EN_REVISION, actor,
                    reason.length() > 1000 ? reason.substring(0, 1000) : reason, WorkflowEventType.CASE_REOPENED);
            request.decide(ReopenStatus.APROBADA, actor.id(), cleanNote);
        } else {
            request.decide(ReopenStatus.RECHAZADA, actor.id(), cleanNote);
        }
        reopens.save(request);
        audit.record(approve ? WorkflowEventType.REOPEN_APPROVED : WorkflowEventType.REOPEN_REJECTED, actor,
                "CASE", id.toString(), "codigo=" + c.getPublicCode());
        return request;
    }

    // ------------------------------------------------------------------ reasignación

    @Transactional
    public CaseAssignment reassign(AuthUser actor, UUID id, UUID assigneeId, String note) {
        guard.requireRole(actor, "CASE_REASSIGN", Roles.SUPERVISOR_PLANTA);
        TechnicalCase c = lock(id);
        access.requireVisible(actor, c, "CASE_REASSIGN");
        if (!REASSIGNABLE.contains(c.getStatus())) {
            throw new ConflictException("Solo se puede reasignar un caso escalado, en revisión o resuelto");
        }
        User assignee = users.findById(assigneeId)
                .orElseThrow(() -> new InvalidRequestException("El responsable indicado no existe"));
        boolean specialist = assignee.getRoles().stream()
                .anyMatch(r -> Roles.ESPECIALISTA_TECNICO.equals(r.getName()));
        boolean inScope = assignee.getPlantIds().contains(c.getPlantId())
                && (assignee.getAssetIds().isEmpty() || assignee.getAssetIds().contains(c.getAssetId()));
        if (!assignee.isEnabled() || !specialist || !inScope) {
            throw new InvalidRequestException(
                    "El responsable debe ser un especialista técnico habilitado con acceso a la planta y al activo");
        }
        var current = assignments.findByCaseIdAndActiveTrue(id);
        if (current.isPresent() && current.get().getAssigneeId().equals(assigneeId)) {
            throw new ConflictException("El caso ya está asignado a ese responsable");
        }
        String from = "ninguno";
        if (current.isPresent()) {
            CaseAssignment old = current.get();
            from = old.getAssigneeId().toString();
            old.setActive(false);
            assignments.saveAndFlush(old); // libera el índice único de asignación activa antes de insertar
        }
        CaseAssignment created = assignments.save(new CaseAssignment(id, assigneeId, actor.id()));
        audit.record(WorkflowEventType.CASE_REASSIGNED, actor, "CASE", id.toString(),
                "codigo=" + c.getPublicCode() + ";de=" + from + ";a=" + assigneeId
                        + (note == null || note.isBlank() ? "" : ";nota=" + note.trim()));
        return created;
    }

    // ------------------------------------------------------------------ consulta

    @Transactional(readOnly = true)
    public CaseWorkflowView workflowOf(AuthUser actor, UUID id) {
        guard.requireRole(actor, "CASE_WORKFLOW_READ", Roles.TECNICO_MANTENIMIENTO, Roles.ESPECIALISTA_TECNICO,
                Roles.SUPERVISOR_PLANTA);
        TechnicalCase c = cases.findById(id).orElseThrow(() -> new NotFoundException("Incidencia no encontrada"));
        access.requireVisible(actor, c, "CASE_WORKFLOW_READ");
        return new CaseWorkflowView(opinions.findByCaseIdOrderByCreatedAtAsc(id),
                assignments.findByCaseIdAndActiveTrue(id).orElse(null),
                reopens.findByCaseIdOrderByCreatedAtAsc(id));
    }

    // ------------------------------------------------------------------ auxiliares

    private TechnicalCase lock(UUID id) {
        return cases.lockById(id).orElseThrow(() -> new NotFoundException("Incidencia no encontrada"));
    }

    private static void requireAssignee(CaseAssignment active, AuthUser actor) {
        if (active != null && !active.getAssigneeId().equals(actor.id())) {
            throw new ConflictException("El caso está asignado a otro especialista");
        }
    }

    /** Hay dictamen si se registró alguno desde la última vez que el caso entró en revisión. */
    private boolean hasOpinionInCurrentReview(UUID caseId) {
        return historyQuery.findFirstByCaseIdAndToStatusOrderByCreatedAtDesc(caseId, CaseStatus.EN_REVISION)
                .map(entry -> opinions.existsByCaseIdAndCreatedAtGreaterThanEqual(caseId, entry.getCreatedAt()))
                .orElse(false);
    }

    private CaseDetail detailOf(TechnicalCase c) {
        return new CaseDetail(c, attachments.findByCaseIdOrderByCreatedAtAsc(c.getId()),
                history.findByCaseIdOrderByCreatedAtAsc(c.getId()));
    }
}
