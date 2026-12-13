package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.ProductionLine;

import java.time.Instant;
import java.util.UUID;

public record LineResponse(UUID id, UUID plantId, String code, String name, boolean active,
                           Instant createdAt, Instant updatedAt) {

    public static LineResponse from(ProductionLine l) {
        return new LineResponse(l.getId(), l.getPlantId(), l.getCode(), l.getName(), l.isActive(),
                l.getCreatedAt(), l.getUpdatedAt());
    }
}
