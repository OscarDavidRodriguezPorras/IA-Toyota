package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.Document;
import com.toyota.diagnostico.domain.model.DocumentStatus;
import com.toyota.diagnostico.domain.model.DocumentType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record DocumentResponse(UUID id, String code, String title, DocumentType docType, UUID plantId,
                               String equipmentFamily, String manufacturer, String compatibleModel,
                               String language, DocumentStatus status, int currentVersion,
                               LocalDate effectiveDate, LocalDate expiryDate, String provenance,
                               UUID createdBy, Instant createdAt, Instant updatedAt) {

    public static DocumentResponse from(Document d) {
        return new DocumentResponse(d.getId(), d.getCode(), d.getTitle(), d.getDocType(), d.getPlantId(),
                d.getEquipmentFamily(), d.getManufacturer(), d.getCompatibleModel(), d.getLanguage(),
                d.getStatus(), d.getCurrentVersion(), d.getEffectiveDate(), d.getExpiryDate(), d.getProvenance(),
                d.getCreatedBy(), d.getCreatedAt(), d.getUpdatedAt());
    }
}
