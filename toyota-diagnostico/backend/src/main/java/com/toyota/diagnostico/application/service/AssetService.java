package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import com.toyota.diagnostico.application.exception.NotFoundException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.support.Texts;
import com.toyota.diagnostico.domain.model.AdminEventType;
import com.toyota.diagnostico.domain.model.Asset;
import com.toyota.diagnostico.domain.model.ProductionLine;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.infrastructure.persistence.AssetRepository;
import com.toyota.diagnostico.infrastructure.persistence.ProductionLineRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

@Service
public class AssetService {

    public static final Set<String> SORT_FIELDS = Set.of("code", "name", "equipmentFamily", "createdAt");

    private final AssetRepository assets;
    private final ProductionLineRepository lines;
    private final AccessGuard guard;
    private final AuditService audit;

    public AssetService(AssetRepository assets, ProductionLineRepository lines,
                        AccessGuard guard, AuditService audit) {
        this.assets = assets;
        this.lines = lines;
        this.guard = guard;
        this.audit = audit;
    }

    /**
     * El administrador ve todos los activos. El resto, solo los de sus plantas y, si tiene
     * restricción por activo, únicamente los activos asignados.
     */
    @Transactional(readOnly = true)
    public Page<Asset> list(AuthUser actor, UUID plantId, UUID lineId, String q, Boolean active,
                            Pageable pageable) {
        if (plantId != null) {
            guard.requirePlantAccess(actor, plantId, "ASSET_LIST");
        }
        Specification<Asset> spec = (root, query, cb) -> cb.conjunction();
        if (plantId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("plantId"), plantId));
        }
        if (lineId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("lineId"), lineId));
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
            Set<UUID> allowedPlants = actor.plantIds();
            if (allowedPlants.isEmpty()) {
                return Page.empty(pageable);
            }
            spec = spec.and((root, query, cb) -> root.get("plantId").in(allowedPlants));
            if (!actor.assetIds().isEmpty()) {
                Set<UUID> allowedAssets = actor.assetIds();
                spec = spec.and((root, query, cb) -> root.get("id").in(allowedAssets));
            }
        }
        return assets.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Asset get(AuthUser actor, UUID id) {
        Asset asset = find(id);
        guard.requireAssetAccess(actor, asset.getPlantId(), asset.getId(), "ASSET_READ");
        return asset;
    }

    @Transactional
    public Asset create(AuthUser actor, UUID lineId, String code, String name, String equipmentFamily) {
        guard.requireRole(actor, "ASSET_CREATE", Roles.ADMINISTRADOR_PLATAFORMA);
        ProductionLine line = lines.findById(lineId).orElseThrow(() -> new NotFoundException("Línea no encontrada"));
        if (!line.isActive()) {
            throw new ConflictException("La línea está inactiva");
        }
        String normalized = Texts.code(code);
        if (assets.existsByPlantIdAndCode(line.getPlantId(), normalized)) {
            throw new ConflictException("Ya existe un activo con ese código en la planta");
        }
        Asset asset = assets.save(new Asset(line.getPlantId(), line.getId(), normalized,
                name.trim(), equipmentFamily.trim()));
        audit.record(AdminEventType.ASSET_CREATED, actor, "ASSET", asset.getId().toString(),
                "code=" + normalized + ";line=" + lineId);
        return asset;
    }

    @Transactional
    public Asset update(AuthUser actor, UUID id, String name, String equipmentFamily, boolean active) {
        guard.requireRole(actor, "ASSET_UPDATE", Roles.ADMINISTRADOR_PLATAFORMA);
        Asset asset = find(id);
        boolean deactivating = asset.isActive() && !active;
        boolean reactivating = !asset.isActive() && active;
        if (reactivating && !lines.findById(asset.getLineId()).map(ProductionLine::isActive).orElse(false)) {
            throw new ConflictException("La línea del activo está inactiva");
        }
        asset.setName(name.trim());
        asset.setEquipmentFamily(equipmentFamily.trim());
        asset.setActive(active);
        audit.record(deactivating ? AdminEventType.ASSET_DEACTIVATED : AdminEventType.ASSET_UPDATED,
                actor, "ASSET", id.toString(), "code=" + asset.getCode() + ";active=" + active);
        return asset;
    }

    @Transactional
    public void deactivate(AuthUser actor, UUID id) {
        guard.requireRole(actor, "ASSET_DEACTIVATE", Roles.ADMINISTRADOR_PLATAFORMA);
        Asset asset = find(id);
        if (!asset.isActive()) {
            return;
        }
        asset.setActive(false);
        audit.record(AdminEventType.ASSET_DEACTIVATED, actor, "ASSET", id.toString(), "code=" + asset.getCode());
    }

    private Asset find(UUID id) {
        return assets.findById(id).orElseThrow(() -> new NotFoundException("Activo no encontrado"));
    }
}
