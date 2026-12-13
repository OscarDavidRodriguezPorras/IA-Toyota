package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.RiskLevel;
import com.toyota.diagnostico.domain.model.TechnicalCase;

import java.time.Instant;
import java.util.UUID;

public record CaseSummaryResponse(UUID id, String publicCode, UUID plantId, UUID lineId, UUID assetId,
                                  String equipmentFamily, String category, String subcategory,
                                  RiskLevel riskLevel, CaseStatus status, String symptomsPreview,
                                  Instant createdAt, Instant updatedAt) {

    public static CaseSummaryResponse from(TechnicalCase c) {
        String symptoms = c.getSymptoms();
        String preview = symptoms.length() > 120 ? symptoms.substring(0, 120) + "…" : symptoms;
        return new CaseSummaryResponse(c.getId(), c.getPublicCode(), c.getPlantId(), c.getLineId(), c.getAssetId(),
                c.getEquipmentFamily(), c.getCategory(), c.getSubcategory(), c.getRiskLevel(), c.getStatus(),
                preview, c.getCreatedAt(), c.getUpdatedAt());
    }
}
