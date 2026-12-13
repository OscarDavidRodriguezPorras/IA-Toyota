package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import com.toyota.diagnostico.application.exception.NotFoundException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.support.Texts;
import com.toyota.diagnostico.domain.model.AdminEventType;
import com.toyota.diagnostico.domain.model.Plant;
import com.toyota.diagnostico.domain.model.Roles;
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
public class PlantService {

    public static final Set<String> SORT_FIELDS = Set.of("code", "name", "createdAt");

    private final PlantRepository plants;
    private final ProductionLineRepository lines;
    private final AccessGuard guard;
    private final AuditService audit;

    public PlantService(PlantRepository plants, ProductionLineRepository lines,
                        AccessGuard guard, AuditService audit) {
        this.plants = plants;
        this.lines = lines;
        this.guard = guard;
        this.audit = audit;
    }

    /** El administrador ve todas las plantas; el resto, solo las que tiene asignadas. */
    @Transactional(readOnly = true)
    public Page<Plant> list(AuthUser actor, String q, Boolean active, Pageable pageable) {
        Specification<Plant> spec = (root, query, cb) -> cb.conjunction();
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
            spec = spec.and((root, query, cb) -> root.get("id").in(allowed));
        }
        return plants.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public Plant get(AuthUser actor, UUID id) {
        guard.requirePlantAccess(actor, id, "PLANT_READ");
        return find(id);
    }

    @Transactional
    public Plant create(AuthUser actor, String code, String name, String location) {
        guard.requireRole(actor, "PLANT_CREATE", Roles.ADMINISTRADOR_PLATAFORMA);
        String normalized = Texts.code(code);
        if (plants.existsByCode(normalized)) {
            throw new ConflictException("Ya existe una planta con ese código");
        }
        Plant plant = plants.save(new Plant(normalized, name.trim(), Texts.blankToNull(location)));
        audit.record(AdminEventType.PLANT_CREATED, actor, "PLANT", plant.getId().toString(), "code=" + normalized);
        return plant;
    }

    @Transactional
    public Plant update(AuthUser actor, UUID id, String name, String location, boolean active) {
        guard.requireRole(actor, "PLANT_UPDATE", Roles.ADMINISTRADOR_PLATAFORMA);
        Plant plant = find(id);
        boolean deactivating = plant.isActive() && !active;
        if (deactivating && lines.existsByPlantIdAndActiveTrue(id)) {
            throw new ConflictException("La planta tiene líneas de producción activas; desactívelas primero");
        }
        plant.setName(name.trim());
        plant.setLocation(Texts.blankToNull(location));
        plant.setActive(active);
        audit.record(deactivating ? AdminEventType.PLANT_DEACTIVATED : AdminEventType.PLANT_UPDATED,
                actor, "PLANT", id.toString(), "code=" + plant.getCode() + ";active=" + active);
        return plant;
    }

    /** Baja lógica: se conserva el histórico y la trazabilidad. */
    @Transactional
    public void deactivate(AuthUser actor, UUID id) {
        guard.requireRole(actor, "PLANT_DEACTIVATE", Roles.ADMINISTRADOR_PLATAFORMA);
        Plant plant = find(id);
        if (!plant.isActive()) {
            return;
        }
        if (lines.existsByPlantIdAndActiveTrue(id)) {
            throw new ConflictException("La planta tiene líneas de producción activas; desactívelas primero");
        }
        plant.setActive(false);
        audit.record(AdminEventType.PLANT_DEACTIVATED, actor, "PLANT", id.toString(), "code=" + plant.getCode());
    }

    private Plant find(UUID id) {
        return plants.findById(id).orElseThrow(() -> new NotFoundException("Planta no encontrada"));
    }
}
