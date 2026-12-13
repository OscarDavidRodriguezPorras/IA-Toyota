package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.CaseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CaseAssignmentRepository extends JpaRepository<CaseAssignment, UUID> {

    Optional<CaseAssignment> findByCaseIdAndActiveTrue(UUID caseId);
}
