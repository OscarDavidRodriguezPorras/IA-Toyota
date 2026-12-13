package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import com.toyota.diagnostico.application.exception.InvalidRequestException;
import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.CaseEventType;
import com.toyota.diagnostico.domain.model.CaseStateHistory;
import com.toyota.diagnostico.domain.model.CaseStateMachine;
import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.TechnicalCase;
import com.toyota.diagnostico.infrastructure.persistence.CaseStateHistoryRepository;
import org.springframework.stereotype.Component;

/**
 * Único punto por el que cambia el estado de una incidencia. Valida la transición, exige un motivo,
 * registra actor, fecha UTC y motivo en el historial, y audita. Debe llamarse dentro de una transacción
 * con la incidencia bloqueada.
 */
@Component
public class CaseTransitionService {

    private final CaseStateHistoryRepository history;
    private final AuditService audit;

    public CaseTransitionService(CaseStateHistoryRepository history, AuditService audit) {
        this.history = history;
        this.audit = audit;
    }

    public void apply(TechnicalCase c, CaseStatus to, AuthUser actor, String reason, String specificEvent) {
        CaseStatus from = c.getStatus();
        if (!CaseStateMachine.canTransition(from, to)) {
            throw new ConflictException("Transición de estado no permitida: " + from + " a " + to);
        }
        if (reason == null || reason.isBlank()) {
            throw new InvalidRequestException("El motivo es obligatorio");
        }
        String trimmed = reason.trim();
        if (trimmed.length() > 1000) {
            throw new InvalidRequestException("El motivo no puede superar 1000 caracteres");
        }
        c.setStatus(to);
        history.save(new CaseStateHistory(c.getId(), from, to, actor.id(), trimmed));
        String payload = "codigo=" + c.getPublicCode() + ";de=" + from + ";a=" + to;
        audit.record(CaseEventType.CASE_STATE_CHANGED, actor, "CASE", c.getId().toString(), payload);
        if (specificEvent != null) {
            audit.record(specificEvent, actor, "CASE", c.getId().toString(), payload);
        }
    }
}
