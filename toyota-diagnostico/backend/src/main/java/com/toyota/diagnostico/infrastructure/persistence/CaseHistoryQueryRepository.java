package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.CaseStateHistory;
import com.toyota.diagnostico.domain.model.CaseStatus;
import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

/** Consultas de solo lectura sobre el historial de estados. */
public interface CaseHistoryQueryRepository extends Repository<CaseStateHistory, UUID> {

    Optional<CaseStateHistory> findFirstByCaseIdAndToStatusOrderByCreatedAtDesc(UUID caseId, CaseStatus toStatus);
}
