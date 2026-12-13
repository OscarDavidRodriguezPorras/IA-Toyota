package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.Asset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface AssetRepository extends JpaRepository<Asset, UUID>, JpaSpecificationExecutor<Asset> {

    boolean existsByPlantIdAndCode(UUID plantId, String code);

    boolean existsByLineIdAndActiveTrue(UUID lineId);
}
