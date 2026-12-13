package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.AdminEventType;
import com.toyota.diagnostico.domain.model.Roles;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Autorización en el backend (rol, planta y activo). Cada denegación queda auditada
 * en una transacción independiente y responde 403.
 */
@Component
public class AccessGuard {

    private final AuditService audit;

    public AccessGuard(AuditService audit) {
        this.audit = audit;
    }

    public boolean isAdmin(AuthUser actor) {
        return actor.hasRole(Roles.ADMINISTRADOR_PLATAFORMA);
    }

    public void requireRole(AuthUser actor, String operation, String... allowedRoles) {
        for (String role : allowedRoles) {
            if (actor.hasRole(role)) {
                return;
            }
        }
        deny(actor, operation, "motivo=rol");
    }

    public void requirePlantAccess(AuthUser actor, UUID plantId, String operation) {
        if (isAdmin(actor) || actor.canAccessPlant(plantId)) {
            return;
        }
        deny(actor, operation, "motivo=planta;planta=" + plantId);
    }

    public void requireAssetAccess(AuthUser actor, UUID plantId, UUID assetId, String operation) {
        if (isAdmin(actor) || actor.canAccessAsset(plantId, assetId)) {
            return;
        }
        deny(actor, operation, "motivo=activo;activo=" + assetId);
    }

    private void deny(AuthUser actor, String operation, String detail) {
        audit.recordIndependent(AdminEventType.ACCESS_DENIED, actor, null, null,
                "operacion=" + operation + ";" + detail);
        throw new AccessDeniedException("Acceso denegado");
    }
}
