package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import com.toyota.diagnostico.application.exception.InvalidRequestException;
import com.toyota.diagnostico.application.exception.NotFoundException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.support.Texts;
import com.toyota.diagnostico.domain.model.Document;
import com.toyota.diagnostico.domain.model.DocumentStatus;
import com.toyota.diagnostico.domain.model.DocumentVersion;
import com.toyota.diagnostico.domain.model.Plant;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.domain.model.WorkflowEventType;
import com.toyota.diagnostico.infrastructure.persistence.DocumentRepository;
import com.toyota.diagnostico.infrastructure.persistence.DocumentVersionRepository;
import com.toyota.diagnostico.infrastructure.persistence.PlantRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Metadatos documentales (Fase 1: no se almacena ni procesa el contenido).
 * Gestiona el Administrador Documental; el Administrador de Plataforma no tiene acceso.
 * El resto de roles solo consulta documentos VIGENTES aplicables a sus plantas.
 */
@Service
public class DocumentService {

    public static final Set<String> SORT_FIELDS = Set.of("code", "title", "createdAt", "effectiveDate");

    private static final String[] READERS = {Roles.ADMINISTRADOR_DOCUMENTAL, Roles.AUDITOR_SEGURIDAD,
            Roles.TECNICO_MANTENIMIENTO, Roles.ESPECIALISTA_TECNICO, Roles.SUPERVISOR_PLANTA};

    private final DocumentRepository documents;
    private final DocumentVersionRepository versions;
    private final PlantRepository plants;
    private final AccessGuard guard;
    private final AuditService audit;

    public DocumentService(DocumentRepository documents, DocumentVersionRepository versions,
                           PlantRepository plants, AccessGuard guard, AuditService audit) {
        this.documents = documents;
        this.versions = versions;
        this.plants = plants;
        this.guard = guard;
        this.audit = audit;
    }

    // ------------------------------------------------------------------ consulta

    @Transactional(readOnly = true)
    public Page<Document> list(AuthUser actor, DocumentFilter filter, Pageable pageable) {
        guard.requireRole(actor, "DOCUMENT_LIST", READERS);
        Specification<Document> spec = (root, query, cb) -> cb.conjunction();
        if (!seesEverything(actor)) {
            Set<UUID> allowedPlants = actor.plantIds();
            LocalDate today = LocalDate.now(ZoneOffset.UTC);
            spec = spec.and((root, query, cb) -> {
                List<Predicate> applicable = new ArrayList<>();
                applicable.add(cb.isNull(root.get("plantId")));
                if (!allowedPlants.isEmpty()) {
                    applicable.add(root.get("plantId").in(allowedPlants));
                }
                return cb.and(
                        cb.equal(root.get("status"), DocumentStatus.VIGENTE),
                        cb.or(applicable.toArray(new Predicate[0])),
                        cb.or(cb.isNull(root.get("expiryDate")), cb.greaterThanOrEqualTo(root.<LocalDate>get("expiryDate"), today)));
            });
        }
        if (filter.status() != null) {
            DocumentStatus status = filter.status();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (filter.docType() != null) {
            var type = filter.docType();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("docType"), type));
        }
        if (filter.plantId() != null) {
            UUID plantId = filter.plantId();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("plantId"), plantId));
        }
        if (filter.equipmentFamily() != null && !filter.equipmentFamily().isBlank()) {
            String family = filter.equipmentFamily().trim().toLowerCase(Locale.ROOT);
            spec = spec.and((root, query, cb) -> cb.equal(cb.lower(root.<String>get("equipmentFamily")), family));
        }
        if (filter.language() != null && !filter.language().isBlank()) {
            String language = filter.language().trim().toLowerCase(Locale.ROOT);
            spec = spec.and((root, query, cb) -> cb.equal(cb.lower(root.<String>get("language")), language));
        }
        if (filter.q() != null && !filter.q().isBlank()) {
            String pattern = Texts.likePattern(filter.q());
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.<String>get("code")), pattern, '\\'),
                    cb.like(cb.lower(root.<String>get("title")), pattern, '\\')));
        }
        return documents.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Document get(AuthUser actor, UUID id) {
        guard.requireRole(actor, "DOCUMENT_READ", READERS);
        Document doc = find(id);
        requireVisible(actor, doc);
        return doc;
    }

    @Transactional(readOnly = true)
    public List<DocumentVersion> versionsOf(AuthUser actor, UUID id) {
        Document doc = get(actor, id);
        return versions.findByDocumentIdOrderByVersionAsc(doc.getId());
    }

    // ------------------------------------------------------------------ gestión

    @Transactional
    public Document register(AuthUser actor, DocumentData data) {
        guard.requireRole(actor, "DOCUMENT_REGISTER", Roles.ADMINISTRADOR_DOCUMENTAL);
        String code = Texts.code(data.code());
        if (documents.existsByCode(code)) {
            throw new ConflictException("Ya existe un documento con ese código");
        }
        validate(data);
        Document doc = new Document(code, data.title().trim(), data.docType(), actor.id());
        apply(doc, data);
        documents.save(doc);
        versions.save(new DocumentVersion(doc.getId(), 1, "Registro inicial de metadatos", actor.id()));
        audit.record(WorkflowEventType.DOCUMENT_REGISTERED, actor, "DOCUMENT", doc.getId().toString(),
                "codigo=" + code);
        return doc;
    }

    @Transactional
    public Document update(AuthUser actor, UUID id, DocumentData data) {
        guard.requireRole(actor, "DOCUMENT_UPDATE", Roles.ADMINISTRADOR_DOCUMENTAL);
        Document doc = lock(id);
        if (doc.getStatus() != DocumentStatus.BORRADOR) {
            throw new ConflictException("Solo se pueden editar los metadatos de un documento en borrador");
        }
        validate(data);
        doc.setTitle(data.title().trim());
        doc.setDocType(data.docType());
        apply(doc, data);
        audit.record(WorkflowEventType.DOCUMENT_UPDATED, actor, "DOCUMENT", id.toString(),
                "codigo=" + doc.getCode());
        return doc;
    }

    @Transactional
    public Document submit(AuthUser actor, UUID id) {
        return change(actor, id, DocumentStatus.EN_REVISION, WorkflowEventType.DOCUMENT_SUBMITTED, "DOCUMENT_SUBMIT");
    }

    @Transactional
    public Document approve(AuthUser actor, UUID id) {
        guard.requireRole(actor, "DOCUMENT_APPROVE", Roles.ADMINISTRADOR_DOCUMENTAL);
        Document doc = lock(id);
        requireTransition(doc, DocumentStatus.VIGENTE);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        if (doc.getExpiryDate() != null && doc.getExpiryDate().isBefore(today)) {
            throw new ConflictException("No se puede aprobar un documento con fecha de vencimiento pasada");
        }
        if (doc.getEffectiveDate() == null) {
            doc.setEffectiveDate(today);
        }
        doc.setStatus(DocumentStatus.VIGENTE);
        audit.record(WorkflowEventType.DOCUMENT_APPROVED, actor, "DOCUMENT", id.toString(),
                "codigo=" + doc.getCode() + ";version=" + doc.getCurrentVersion());
        return doc;
    }

    @Transactional
    public Document returnToDraft(AuthUser actor, UUID id, String reason) {
        guard.requireRole(actor, "DOCUMENT_RETURN", Roles.ADMINISTRADOR_DOCUMENTAL);
        if (reason == null || reason.trim().length() < 10) {
            throw new InvalidRequestException("El motivo de la devolución debe tener al menos 10 caracteres");
        }
        Document doc = lock(id);
        requireTransition(doc, DocumentStatus.BORRADOR);
        doc.setStatus(DocumentStatus.BORRADOR);
        audit.record(WorkflowEventType.DOCUMENT_RETURNED, actor, "DOCUMENT", id.toString(),
                "codigo=" + doc.getCode() + ";motivo=" + reason.trim());
        return doc;
    }

    @Transactional
    public Document obsolete(AuthUser actor, UUID id) {
        return change(actor, id, DocumentStatus.OBSOLETO, WorkflowEventType.DOCUMENT_OBSOLETED, "DOCUMENT_OBSOLETE");
    }

    /**
     * Registra una nueva versión. Con el modelo actual (estado a nivel de documento) la nueva versión
     * vuelve el documento a BORRADOR hasta que se revise y apruebe; el estado por versión llegará con
     * la ingesta de contenido (Fase 2).
     */
    @Transactional
    public Document addVersion(AuthUser actor, UUID id, String changeNote) {
        guard.requireRole(actor, "DOCUMENT_ADD_VERSION", Roles.ADMINISTRADOR_DOCUMENTAL);
        Document doc = lock(id);
        if (doc.getStatus() != DocumentStatus.BORRADOR && doc.getStatus() != DocumentStatus.VIGENTE) {
            throw new ConflictException("Solo se puede agregar una versión a un documento en borrador o vigente");
        }
        int next = doc.getCurrentVersion() + 1;
        versions.save(new DocumentVersion(id, next, Texts.blankToNull(changeNote), actor.id()));
        doc.setCurrentVersion(next);
        doc.setStatus(DocumentStatus.BORRADOR);
        audit.record(WorkflowEventType.DOCUMENT_VERSION_ADDED, actor, "DOCUMENT", id.toString(),
                "codigo=" + doc.getCode() + ";version=" + next);
        return doc;
    }

    // ------------------------------------------------------------------ auxiliares

    private Document change(AuthUser actor, UUID id, DocumentStatus to, String event, String operation) {
        guard.requireRole(actor, operation, Roles.ADMINISTRADOR_DOCUMENTAL);
        Document doc = lock(id);
        requireTransition(doc, to);
        doc.setStatus(to);
        audit.record(event, actor, "DOCUMENT", id.toString(), "codigo=" + doc.getCode());
        return doc;
    }

    private static void requireTransition(Document doc, DocumentStatus to) {
        if (!DocumentStatus.canTransition(doc.getStatus(), to)) {
            throw new ConflictException("Transición documental no permitida: " + doc.getStatus() + " a " + to);
        }
    }

    private void validate(DocumentData data) {
        if (data.effectiveDate() != null && data.expiryDate() != null
                && data.expiryDate().isBefore(data.effectiveDate())) {
            throw new InvalidRequestException("La fecha de vencimiento no puede ser anterior a la de vigencia");
        }
        if (data.plantId() != null) {
            Plant plant = plants.findById(data.plantId())
                    .orElseThrow(() -> new InvalidRequestException("La planta indicada no existe"));
            if (!plant.isActive()) {
                throw new InvalidRequestException("La planta indicada está inactiva");
            }
        }
    }

    private static void apply(Document doc, DocumentData data) {
        doc.setPlantId(data.plantId());
        doc.setEquipmentFamily(Texts.blankToNull(data.equipmentFamily()));
        doc.setManufacturer(Texts.blankToNull(data.manufacturer()));
        doc.setCompatibleModel(Texts.blankToNull(data.compatibleModel()));
        doc.setLanguage(data.language().trim().toLowerCase(Locale.ROOT));
        doc.setEffectiveDate(data.effectiveDate());
        doc.setExpiryDate(data.expiryDate());
        doc.setProvenance(data.provenance().trim());
    }

    private static boolean seesEverything(AuthUser actor) {
        return actor.hasRole(Roles.ADMINISTRADOR_DOCUMENTAL) || actor.hasRole(Roles.AUDITOR_SEGURIDAD);
    }

    private void requireVisible(AuthUser actor, Document doc) {
        if (seesEverything(actor)) {
            return;
        }
        boolean applicable = doc.getPlantId() == null || actor.plantIds().contains(doc.getPlantId());
        boolean current = doc.getStatus() == DocumentStatus.VIGENTE
                && (doc.getExpiryDate() == null || !doc.getExpiryDate().isBefore(LocalDate.now(ZoneOffset.UTC)));
        if (!applicable || !current) {
            throw new NotFoundException("Documento no encontrado");
        }
    }

    private Document find(UUID id) {
        return documents.findById(id).orElseThrow(() -> new NotFoundException("Documento no encontrado"));
    }

    private Document lock(UUID id) {
        return documents.lockById(id).orElseThrow(() -> new NotFoundException("Documento no encontrado"));
    }
}
