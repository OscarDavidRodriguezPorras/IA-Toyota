package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import com.toyota.diagnostico.application.exception.InvalidRequestException;
import com.toyota.diagnostico.application.exception.NotFoundException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.support.HashUtil;
import com.toyota.diagnostico.application.support.Texts;
import com.toyota.diagnostico.domain.model.Asset;
import com.toyota.diagnostico.domain.model.Attachment;
import com.toyota.diagnostico.domain.model.CaseEventType;
import com.toyota.diagnostico.domain.model.CaseStateHistory;
import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.Feedback;
import com.toyota.diagnostico.domain.model.IdempotencyKey;
import com.toyota.diagnostico.domain.model.Plant;
import com.toyota.diagnostico.domain.model.ProductionLine;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.domain.model.TechnicalCase;
import com.toyota.diagnostico.infrastructure.persistence.AssetRepository;
import com.toyota.diagnostico.infrastructure.persistence.AttachmentRepository;
import com.toyota.diagnostico.infrastructure.persistence.CaseStateHistoryRepository;
import com.toyota.diagnostico.infrastructure.persistence.FeedbackRepository;
import com.toyota.diagnostico.infrastructure.persistence.IdempotencyKeyRepository;
import com.toyota.diagnostico.infrastructure.persistence.PlantRepository;
import com.toyota.diagnostico.infrastructure.persistence.ProductionLineRepository;
import com.toyota.diagnostico.infrastructure.persistence.TechnicalCaseRepository;
import com.toyota.diagnostico.infrastructure.storage.FileStorage;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class TechnicalCaseService {

    public static final Set<String> SORT_FIELDS = Set.of("createdAt", "publicCode", "status", "riskLevel");

    private static final Pattern KEY_PATTERN = Pattern.compile("^[A-Za-z0-9._:-]{8,120}$");
    private static final char SEP = '\u001f';

    private final TechnicalCaseRepository cases;
    private final CaseStateHistoryRepository history;
    private final AttachmentRepository attachments;
    private final FeedbackRepository feedbacks;
    private final IdempotencyKeyRepository keys;
    private final AssetRepository assets;
    private final ProductionLineRepository lines;
    private final PlantRepository plants;
    private final AccessGuard guard;
    private final CaseAccess access;
    private final CaseTransitionService transitions;
    private final CaseCodeGenerator codes;
    private final AttachmentInspector inspector;
    private final FileStorage storage;
    private final AuditService audit;
    private final TransactionTemplate tx;

    public TechnicalCaseService(TechnicalCaseRepository cases, CaseStateHistoryRepository history,
                                AttachmentRepository attachments, FeedbackRepository feedbacks,
                                IdempotencyKeyRepository keys, AssetRepository assets,
                                ProductionLineRepository lines, PlantRepository plants,
                                AccessGuard guard, CaseAccess access, CaseTransitionService transitions,
                                CaseCodeGenerator codes, AttachmentInspector inspector, FileStorage storage,
                                AuditService audit, TransactionTemplate tx) {
        this.cases = cases;
        this.history = history;
        this.attachments = attachments;
        this.feedbacks = feedbacks;
        this.keys = keys;
        this.assets = assets;
        this.lines = lines;
        this.plants = plants;
        this.guard = guard;
        this.access = access;
        this.transitions = transitions;
        this.codes = codes;
        this.inspector = inspector;
        this.storage = storage;
        this.audit = audit;
        this.tx = tx;
    }

    // ------------------------------------------------------------------ creación (RF-01 / RF-02)

    public CreateOutcome create(AuthUser actor, String idempotencyKey, CreateCaseCommand cmd,
                                List<UploadedFile> uploads) {
        guard.requireRole(actor, "CASE_CREATE", Roles.TECNICO_MANTENIMIENTO);
        String key = validateKey(idempotencyKey);
        String symptoms = cmd.symptoms() == null ? "" : cmd.symptoms().trim();
        if (symptoms.length() < 15 || symptoms.length() > 4000) {
            throw new InvalidRequestException("Los síntomas deben tener entre 15 y 4000 caracteres");
        }
        String context = Texts.blankToNull(cmd.operationalContext());
        if (context != null && context.length() > 4000) {
            throw new InvalidRequestException("El contexto operacional no puede superar 4000 caracteres");
        }

        // Autorización por planta y activo con los datos que declara el cliente...
        guard.requireAssetAccess(actor, cmd.plantId(), cmd.assetId(), "CASE_CREATE");
        // ...y consistencia contra la base de datos.
        Asset asset = assets.findById(cmd.assetId())
                .orElseThrow(() -> new InvalidRequestException("La planta, la línea y el activo no son consistentes"));
        if (!asset.getPlantId().equals(cmd.plantId()) || !asset.getLineId().equals(cmd.lineId())) {
            throw new InvalidRequestException("La planta, la línea y el activo no son consistentes");
        }
        if (cmd.equipmentFamily() != null && !cmd.equipmentFamily().isBlank()
                && !cmd.equipmentFamily().trim().equalsIgnoreCase(asset.getEquipmentFamily())) {
            throw new InvalidRequestException("La familia de equipo no corresponde al activo seleccionado");
        }
        boolean structureActive = asset.isActive()
                && lines.findById(asset.getLineId()).map(ProductionLine::isActive).orElse(false)
                && plants.findById(asset.getPlantId()).map(Plant::isActive).orElse(false);
        if (!structureActive) {
            throw new ConflictException("El activo, su línea o su planta están inactivos");
        }

        List<ValidatedFile> files = inspector.inspect(uploads);
        String hash = payloadHash(cmd, symptoms, context, files);

        // Camino rápido: la clave ya fue usada y confirmada.
        var existing = keys.findByUserIdAndKeyValue(actor.id(), key);
        if (existing.isPresent()) {
            return replayOrConflict(existing.get(), hash);
        }

        List<String> storedPaths = new ArrayList<>();
        try {
            for (ValidatedFile file : files) {
                storedPaths.add(storage.store(file.content(), file.extension()));
            }
            CreateOutcome outcome = tx.execute(status ->
                    doCreate(actor, key, hash, cmd, asset, symptoms, context, files, storedPaths));
            if (outcome == null) {
                throw new IllegalStateException("La creación no devolvió resultado");
            }
            if (outcome.replay()) {
                storedPaths.forEach(storage::deleteQuietly);
            }
            return outcome;
        } catch (IOException e) {
            storedPaths.forEach(storage::deleteQuietly);
            throw new UncheckedIOException(e);
        } catch (RuntimeException e) {
            storedPaths.forEach(storage::deleteQuietly);
            throw e;
        }
    }

    private CreateOutcome doCreate(AuthUser actor, String key, String hash, CreateCaseCommand cmd, Asset asset,
                                   String symptoms, String context, List<ValidatedFile> files,
                                   List<String> storedPaths) {
        // La clave se registra primero. Si otra solicitud concurrente la usa a la vez, PostgreSQL
        // hace esperar a la segunda hasta que la primera confirme y esta recibe 0 filas.
        if (keys.insertIfAbsent(actor.id(), key, hash) == 0) {
            IdempotencyKey existing = keys.findByUserIdAndKeyValue(actor.id(), key)
                    .orElseThrow(() -> new IllegalStateException("Clave de idempotencia inconsistente"));
            return replayOrConflict(existing, hash);
        }

        String code = codes.next();
        TechnicalCase created = cases.save(new TechnicalCase(code, actor.id(), cmd.plantId(), cmd.lineId(),
                cmd.assetId(), asset.getEquipmentFamily(), symptoms, context));
        history.save(new CaseStateHistory(created.getId(), null, CaseStatus.RECIBIDO, actor.id(),
                "Incidencia registrada"));
        for (int i = 0; i < files.size(); i++) {
            ValidatedFile f = files.get(i);
            attachments.save(new Attachment(created.getId(), f.originalName(), f.mimeType(),
                    f.content().length, f.sha256(), storedPaths.get(i), actor.id()));
        }
        keys.attachCase(actor.id(), key, created.getId());
        audit.record(CaseEventType.CASE_CREATED, actor, "CASE", created.getId().toString(),
                "codigo=" + code + ";adjuntos=" + files.size());
        return new CreateOutcome(detailOf(created), false);
    }

    private CreateOutcome replayOrConflict(IdempotencyKey existing, String hash) {
        if (!existing.getPayloadHash().equals(hash)) {
            throw new ConflictException("La clave de idempotencia ya se usó con un contenido distinto");
        }
        TechnicalCase original = cases.findById(existing.getCaseId())
                .orElseThrow(() -> new IllegalStateException("La incidencia original no existe"));
        return new CreateOutcome(detailOf(original), true);
    }

    private static String validateKey(String key) {
        if (key == null || !KEY_PATTERN.matcher(key.trim()).matches()) {
            throw new InvalidRequestException(
                    "Idempotency-Key debe tener de 8 a 120 caracteres: letras, números, punto, guion, dos puntos o guion bajo");
        }
        return key.trim();
    }

    private static String payloadHash(CreateCaseCommand cmd, String symptoms, String context,
                                      List<ValidatedFile> files) {
        StringBuilder sb = new StringBuilder();
        sb.append(cmd.plantId()).append(SEP)
                .append(cmd.lineId()).append(SEP)
                .append(cmd.assetId()).append(SEP)
                .append(cmd.equipmentFamily() == null ? "" : cmd.equipmentFamily().trim().toLowerCase(Locale.ROOT))
                .append(SEP).append(symptoms)
                .append(SEP).append(context == null ? "" : context);
        for (ValidatedFile file : files) {
            sb.append(SEP).append(file.sha256());
        }
        return HashUtil.sha256Hex(sb.toString());
    }

    // ------------------------------------------------------------------ consulta

    @Transactional(readOnly = true)
    public Page<TechnicalCase> list(AuthUser actor, CaseFilter filter, Pageable pageable) {
        guard.requireRole(actor, "CASE_LIST", Roles.TECNICO_MANTENIMIENTO, Roles.ESPECIALISTA_TECNICO,
                Roles.SUPERVISOR_PLANTA);
        if (filter.plantId() != null) {
            guard.requirePlantAccess(actor, filter.plantId(), "CASE_LIST");
        }
        Set<UUID> allowedPlants = actor.plantIds();
        if (allowedPlants.isEmpty()) {
            return Page.empty(pageable);
        }
        boolean supervisor = actor.hasRole(Roles.SUPERVISOR_PLANTA);
        boolean specialist = actor.hasRole(Roles.ESPECIALISTA_TECNICO);
        boolean technician = actor.hasRole(Roles.TECNICO_MANTENIMIENTO);

        Specification<TechnicalCase> spec = (root, query, cb) -> root.get("plantId").in(allowedPlants);
        if (!actor.assetIds().isEmpty()) {
            Set<UUID> allowedAssets = actor.assetIds();
            spec = spec.and((root, query, cb) -> root.get("assetId").in(allowedAssets));
        }
        spec = spec.and((root, query, cb) -> {
            List<Predicate> any = new ArrayList<>();
            if (supervisor) {
                any.add(cb.conjunction());
            }
            if (specialist) {
                any.add(root.get("status").in(CaseAccess.SPECIALIST_VISIBLE));
            }
            if (technician) {
                any.add(cb.equal(root.get("reporterId"), actor.id()));
            }
            return cb.or(any.toArray(new Predicate[0]));
        });
        if (filter.plantId() != null) {
            UUID plantId = filter.plantId();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("plantId"), plantId));
        }
        if (filter.status() != null) {
            CaseStatus status = filter.status();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (filter.riskLevel() != null) {
            var risk = filter.riskLevel();
            spec = spec.and((root, query, cb) -> cb.equal(root.get("riskLevel"), risk));
        }
        if (filter.category() != null && !filter.category().isBlank()) {
            String category = filter.category().trim().toLowerCase(Locale.ROOT);
            spec = spec.and((root, query, cb) -> cb.equal(cb.lower(root.<String>get("category")), category));
        }
        if (filter.q() != null && !filter.q().isBlank()) {
            String pattern = Texts.likePattern(filter.q());
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.<String>get("publicCode")), pattern, '\\'),
                    cb.like(cb.lower(root.<String>get("symptoms")), pattern, '\\')));
        }
        return cases.findAll(spec, pageable);
    }

    /** Lectura con auditoría (la consulta de una incidencia queda registrada). */
    @Transactional
    public CaseDetail get(AuthUser actor, UUID id) {
        guard.requireRole(actor, "CASE_READ", Roles.TECNICO_MANTENIMIENTO, Roles.ESPECIALISTA_TECNICO,
                Roles.SUPERVISOR_PLANTA);
        TechnicalCase c = find(id);
        access.requireVisible(actor, c, "CASE_READ");
        audit.record(CaseEventType.CASE_VIEWED, actor, "CASE", id.toString(), "codigo=" + c.getPublicCode());
        return detailOf(c);
    }

    // ------------------------------------------------------------------ escalamiento y feedback

    @Transactional
    public CaseDetail escalate(AuthUser actor, UUID id, String reason) {
        guard.requireRole(actor, "CASE_ESCALATE", Roles.TECNICO_MANTENIMIENTO);
        TechnicalCase c = cases.lockById(id).orElseThrow(() -> new NotFoundException("Incidencia no encontrada"));
        access.requireVisible(actor, c, "CASE_ESCALATE");
        access.requireReporter(actor, c, "CASE_ESCALATE");
        transitions.apply(c, CaseStatus.ESCALADO, actor, reason, CaseEventType.CASE_ESCALATED);
        return detailOf(c);
    }

    @Transactional
    public Feedback addFeedback(AuthUser actor, UUID id, int rating, boolean resolved, String proposedCorrection) {
        guard.requireRole(actor, "CASE_FEEDBACK", Roles.TECNICO_MANTENIMIENTO);
        if (rating < 1 || rating > 5) {
            throw new InvalidRequestException("La utilidad debe estar entre 1 y 5");
        }
        TechnicalCase c = find(id);
        access.requireVisible(actor, c, "CASE_FEEDBACK");
        Feedback saved = feedbacks.save(new Feedback(id, actor.id(), (short) rating, resolved,
                Texts.blankToNull(proposedCorrection)));
        audit.record(CaseEventType.FEEDBACK_REGISTERED, actor, "CASE", id.toString(),
                "codigo=" + c.getPublicCode() + ";utilidad=" + rating + ";resuelto=" + resolved);
        return saved;
    }

    // ------------------------------------------------------------------ adjuntos

    @Transactional
    public DownloadableFile download(AuthUser actor, UUID caseId, UUID attachmentId) {
        guard.requireRole(actor, "ATTACHMENT_DOWNLOAD", Roles.TECNICO_MANTENIMIENTO, Roles.ESPECIALISTA_TECNICO,
                Roles.SUPERVISOR_PLANTA);
        TechnicalCase c = find(caseId);
        access.requireVisible(actor, c, "ATTACHMENT_DOWNLOAD");
        Attachment attachment = attachments.findByIdAndCaseId(attachmentId, caseId)
                .orElseThrow(() -> new NotFoundException("Adjunto no encontrado"));
        Path path = storage.resolve(attachment.getStoragePath());
        if (!Files.isRegularFile(path)) {
            throw new NotFoundException("El archivo no está disponible");
        }
        audit.record(CaseEventType.ATTACHMENT_DOWNLOADED, actor, "ATTACHMENT", attachmentId.toString(),
                "caso=" + c.getPublicCode());
        return new DownloadableFile(path, attachment.getFileName(), attachment.getMimeType(),
                attachment.getSizeBytes());
    }

    // ------------------------------------------------------------------ auxiliares

    private TechnicalCase find(UUID id) {
        return cases.findById(id).orElseThrow(() -> new NotFoundException("Incidencia no encontrada"));
    }

    private CaseDetail detailOf(TechnicalCase c) {
        return new CaseDetail(c, attachments.findByCaseIdOrderByCreatedAtAsc(c.getId()),
                history.findByCaseIdOrderByCreatedAtAsc(c.getId()));
    }
}
