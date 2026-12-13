package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.DocumentVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DocumentVersionRepository extends JpaRepository<DocumentVersion, UUID> {

    List<DocumentVersion> findByDocumentIdOrderByVersionAsc(UUID documentId);
}
