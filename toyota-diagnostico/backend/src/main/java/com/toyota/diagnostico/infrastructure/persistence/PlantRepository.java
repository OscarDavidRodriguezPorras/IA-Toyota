package com.toyota.diagnostico.infrastructure.persistence;

import com.toyota.diagnostico.domain.model.Plant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface PlantRepository extends JpaRepository<Plant, UUID>, JpaSpecificationExecutor<Plant> {

    boolean existsByCode(String code);
}
