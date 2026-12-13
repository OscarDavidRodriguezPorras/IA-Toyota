package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.Plant;

import java.time.Instant;
import java.util.UUID;

public record PlantResponse(UUID id, String code, String name, String location, boolean active,
                            Instant createdAt, Instant updatedAt) {

    public static PlantResponse from(Plant p) {
        return new PlantResponse(p.getId(), p.getCode(), p.getName(), p.getLocation(), p.isActive(),
                p.getCreatedAt(), p.getUpdatedAt());
    }
}
