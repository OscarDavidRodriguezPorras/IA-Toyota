package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.AuditEvent;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

import java.util.UUID;

/** Solo lectura: no expone ninguna operación de escritura ni de borrado. */
public interface AuditQueryRepository extends Repository<AuditEvent, UUID>, JpaSpecificationExecutor<AuditEvent> {
}
