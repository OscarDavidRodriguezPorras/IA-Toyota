package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import com.toyota.diagnostico.application.exception.NotFoundException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.support.Texts;
import com.toyota.diagnostico.domain.model.AdminEventType;
import com.toyota.diagnostico.domain.model.Plant;
import com.toyota.diagnostico.domain.model.ProductionLine;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.infrastructure.persistence.AssetRepository;
import com.toyota.diagnostico.infrastructure.persistence.PlantRepository;
import com.toyota.diagnostico.infrastructure.persistence.ProductionLineRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

@Service
public class ProductionLineService {

    public static final Set<String> SORT_FIELDS = Set.of("code", "name", "createdAt");

    private final ProductionLineRepository lines;
    private final PlantRepository plants;
    private final AssetRepository assets;
    private final AccessGuard guard;
    private final AuditService audit;

    public ProductionLineService(ProductionLineRepository lines, PlantRepository plants, AssetRepository assets,
                                 AccessGuard guard, AuditService audit) {
        this.lines = lines;
        this.plants = plants;
        this.assets = assets;
        this.guard = guard;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<ProductionLine> list(AuthUser actor, UUID plantId, String q, Boolean active, Pageable pageable) {
        if (plantId != null) {
            guard.requirePlantAccess(actor, plantId, "LINE_LIST");
        }
        Specification<ProductionLine> spec = (root, query, cb) -> cb.conjunction();
        if (plantId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("plantId"), plantId));
        }
        if (q != null && !q.isBlank()) {
            String pattern = Texts.likePattern(q);
            spec = spec.and((root, query, cb) -> cb.or(
                    cb.like(cb.lower(root.<String>get("name")), pattern, '\\'),
                    cb.like(cb.lower(root.<String>get("code")), pattern, '\\')));
        }
        if (active != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("active"), active));
        }
        if (!guard.isAdmin(actor)) {
            Set<UUID> allowed = actor.plantIds();
            if (allowed.isEmpty()) {
                return Page.empty(pageable);
            }
            spec = spec.and((root, query, cb) -> root.get("plantId").in(allowed));
        }
        return lines.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public ProductionLine get(AuthUser actor, UUID id) {
        ProductionLine line = find(id);
        guard.requirePlantAccess(actor, line.getPlantId(), "LINE_READ");
        return line;
    }

    @Transactional
    public ProductionLine create(AuthUser actor, UUID plantId, String code, String name) {
        guard.requireRole(actor, "LINE_CREATE", Roles.ADMINISTRADOR_PLATAFORMA);
        Plant plant = plants.findById(plantId).orElseThrow(() -> new NotFoundException("Planta no encontrada"));
        if (!plant.isActive()) {
            throw new ConflictException("La planta está inactiva");
        }
        String normalized = Texts.code(code);
        if (lines.existsByPlantIdAndCode(plantId, normalized)) {
            throw new ConflictException("Ya existe una línea con ese código en la planta");
        }
        ProductionLine line = lines.save(new ProductionLine(plantId, normalized, name.trim()));
        audit.record(AdminEventType.LINE_CREATED, actor, "LINE", line.getId().toString(),
                "code=" + normalized + ";plant=" + plantId);
        return line;
    }

    @Transactional
    public ProductionLine update(AuthUser actor, UUID id, String name, boolean active) {
        guard.requireRole(actor, "LINE_UPDATE", Roles.ADMINISTRADOR_PLATAFORMA);
        ProductionLine line = find(id);
        boolean deactivating = line.isActive() && !active;
        boolean reactivating = !line.isActive() && active;
        if (deactivating && assets.existsByLineIdAndActiveTrue(id)) {
            throw new ConflictException("La línea tiene activos activos; desactívelos primero");
        }
        if (reactivating && !plants.findById(line.getPlantId()).map(Plant::isActive).orElse(false)) {
            throw new ConflictException("La planta de la línea está inactiva");
        }
        line.setName(name.trim());
        line.setActive(active);
        audit.record(deactivating ? AdminEventType.LINE_DEACTIVATED : AdminEventType.LINE_UPDATED,
                actor, "LINE", id.toString(), "code=" + line.getCode() + ";active=" + active);
        return line;
    }

    @Transactional
    public void deactivate(AuthUser actor, UUID id) {
        guard.requireRole(actor, "LINE_DEACTIVATE", Roles.ADMINISTRADOR_PLATAFORMA);
        ProductionLine line = find(id);
        if (!line.isActive()) {
            return;
        }
        if (assets.existsByLineIdAndActiveTrue(id)) {
            throw new ConflictException("La línea tiene activos activos; desactívelos primero");
        }
        line.setActive(false);
        audit.record(AdminEventType.LINE_DEACTIVATED, actor, "LINE", id.toString(), "code=" + line.getCode());
    }

    private ProductionLine find(UUID id) {
        return lines.findById(id).orElseThrow(() -> new NotFoundException("Línea no encontrada"));
    }
}
