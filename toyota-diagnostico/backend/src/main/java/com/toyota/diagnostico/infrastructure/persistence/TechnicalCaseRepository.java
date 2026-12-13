package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.TechnicalCase;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface TechnicalCaseRepository
        extends JpaRepository<TechnicalCase, UUID>, JpaSpecificationExecutor<TechnicalCase> {

    /** Bloqueo de escritura para que dos transiciones simultáneas del mismo caso no se pisen. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from TechnicalCase c where c.id = :id")
    Optional<TechnicalCase> lockById(@Param("id") UUID id);
}
