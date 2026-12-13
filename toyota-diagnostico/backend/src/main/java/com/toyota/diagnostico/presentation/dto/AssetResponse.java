package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.Asset;

import java.time.Instant;
import java.util.UUID;

public record AssetResponse(UUID id, UUID plantId, UUID lineId, String code, String name,
                            String equipmentFamily, boolean active, Instant createdAt, Instant updatedAt) {

    public static AssetResponse from(Asset a) {
        return new AssetResponse(a.getId(), a.getPlantId(), a.getLineId(), a.getCode(), a.getName(),
                a.getEquipmentFamily(), a.isActive(), a.getCreatedAt(), a.getUpdatedAt());
    }
}
