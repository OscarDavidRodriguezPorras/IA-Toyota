package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.AdminEventType;
import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.Roles;
import com.toyota.diagnostico.domain.model.TechnicalCase;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.Set;

/**
 * Quién puede ver una incidencia (siempre dentro de sus plantas y activos autorizados):
 * - Supervisor de planta: todas las de su planta.
 * - Especialista técnico: las que ya fueron escaladas (escalado, en revisión, resuelto, cerrado).
 * - Técnico de mantenimiento: las que él mismo registró.
 * Cualquier otro rol (incluido el administrador de plataforma y el auditor) no accede al contenido.
 */
@Component
public class CaseAccess {

    public static final Set<CaseStatus> SPECIALIST_VISIBLE =
            EnumSet.of(CaseStatus.ESCALADO, CaseStatus.EN_REVISION, CaseStatus.RESUELTO, CaseStatus.CERRADO);

    private final AuditService audit;

    public CaseAccess(AuditService audit) {
        this.audit = audit;
    }

    public boolean canSee(AuthUser actor, TechnicalCase c) {
        if (!actor.canAccessAsset(c.getPlantId(), c.getAssetId())) {
            return false;
        }
        if (actor.hasRole(Roles.SUPERVISOR_PLANTA)) {
            return true;
        }
        if (actor.hasRole(Roles.ESPECIALISTA_TECNICO) && SPECIALIST_VISIBLE.contains(c.getStatus())) {
            return true;
        }
        return actor.hasRole(Roles.TECNICO_MANTENIMIENTO) && c.getReporterId().equals(actor.id());
    }

    public void requireVisible(AuthUser actor, TechnicalCase c, String operation) {
        if (!canSee(actor, c)) {
            deny(actor, operation, c);
        }
    }

    public void requireReporter(AuthUser actor, TechnicalCase c, String operation) {
        if (!c.getReporterId().equals(actor.id())) {
            deny(actor, operation, c);
        }
    }

    private void deny(AuthUser actor, String operation, TechnicalCase c) {
        audit.recordIndependent(AdminEventType.ACCESS_DENIED, actor, "CASE", c.getId().toString(),
                "operacion=" + operation);
        throw new AccessDeniedException("Acceso denegado");
    }
}
