package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.ReopenRequest;
import com.toyota.diagnostico.domain.model.ReopenStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ReopenRequestRepository extends JpaRepository<ReopenRequest, UUID> {

    List<ReopenRequest> findByCaseIdOrderByCreatedAtAsc(UUID caseId);

    Optional<ReopenRequest> findByIdAndCaseId(UUID id, UUID caseId);

    boolean existsByCaseIdAndStatus(UUID caseId, ReopenStatus status);
}
