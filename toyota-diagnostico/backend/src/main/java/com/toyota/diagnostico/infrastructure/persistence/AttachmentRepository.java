package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AttachmentRepository extends JpaRepository<Attachment, UUID> {

    List<Attachment> findByCaseIdOrderByCreatedAtAsc(UUID caseId);

    Optional<Attachment> findByIdAndCaseId(UUID id, UUID caseId);
}
