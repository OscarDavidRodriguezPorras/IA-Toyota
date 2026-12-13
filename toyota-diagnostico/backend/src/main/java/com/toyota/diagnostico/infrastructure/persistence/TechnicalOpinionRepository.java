package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.TechnicalOpinion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface TechnicalOpinionRepository extends JpaRepository<TechnicalOpinion, UUID> {

    List<TechnicalOpinion> findByCaseIdOrderByCreatedAtAsc(UUID caseId);

    boolean existsByCaseIdAndCreatedAtGreaterThanEqual(UUID caseId, Instant since);
}
