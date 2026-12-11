package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.support.CorrelationIds;
import com.toyota.diagnostico.application.support.HashUtil;
import com.toyota.diagnostico.domain.model.AuditEvent;
import com.toyota.diagnostico.infrastructure.persistence.AuditEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bitácora centralizada. Solo escribe: nunca modifica ni borra eventos.
 * El payload se guarda únicamente como hash SHA-256; no incluir contraseñas ni tokens.
 */
@Service
public class AuditService {

    private final AuditEventRepository repository;

    public AuditService(AuditEventRepository repository) {
        this.repository = repository;
    }

    /** Se une a la transacción de la operación: si esta falla, el evento tampoco queda. */
    @Transactional
    public void record(String eventType, AuthUser actor, String entityType, String entityId, String payload) {
        save(eventType, actor, entityType, entityId, payload);
    }

    /** Transacción propia: el evento se conserva aunque la operación falle (p. ej. login fallido). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordIndependent(String eventType, AuthUser actor, String entityType, String entityId,
                                  String payload) {
        save(eventType, actor, entityType, entityId, payload);
    }

    private void save(String eventType, AuthUser actor, String entityType, String entityId, String payload) {
        repository.save(new AuditEvent(
                actor == null ? null : actor.id(),
                actor == null ? null : actor.roleLabel(),
                eventType,
                CorrelationIds.current(),
                HashUtil.sha256Hex(payload == null ? "" : payload),
                entityType,
                entityId));
    }
}
