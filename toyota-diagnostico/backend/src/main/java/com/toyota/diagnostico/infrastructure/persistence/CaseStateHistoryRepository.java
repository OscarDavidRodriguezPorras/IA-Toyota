package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.CaseStateHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CaseStateHistoryRepository extends JpaRepository<CaseStateHistory, UUID> {

    List<CaseStateHistory> findByCaseIdOrderByCreatedAtAsc(UUID caseId);
}
