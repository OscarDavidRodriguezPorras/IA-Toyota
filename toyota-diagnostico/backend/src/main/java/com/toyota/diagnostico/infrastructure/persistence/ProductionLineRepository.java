package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.ProductionLine;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface ProductionLineRepository
        extends JpaRepository<ProductionLine, UUID>, JpaSpecificationExecutor<ProductionLine> {

    boolean existsByPlantIdAndCode(UUID plantId, String code);

    boolean existsByPlantIdAndActiveTrue(UUID plantId);
}
