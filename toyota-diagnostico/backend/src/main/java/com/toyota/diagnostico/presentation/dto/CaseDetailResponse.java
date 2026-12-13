package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.application.service.CaseDetail;
import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.RiskLevel;
import com.toyota.diagnostico.domain.model.TechnicalCase;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CaseDetailResponse(UUID id, String publicCode, UUID reporterId, UUID plantId, UUID lineId,
                                 UUID assetId, String equipmentFamily, String symptoms,
                                 String operationalContext, String category, String subcategory,
                                 RiskLevel riskLevel, CaseStatus status, Instant createdAt, Instant updatedAt,
                                 List<AttachmentResponse> attachments, List<StateHistoryResponse> history) {

    public static CaseDetailResponse from(CaseDetail detail) {
        TechnicalCase c = detail.technicalCase();
        return new CaseDetailResponse(c.getId(), c.getPublicCode(), c.getReporterId(), c.getPlantId(),
                c.getLineId(), c.getAssetId(), c.getEquipmentFamily(), c.getSymptoms(),
                c.getOperationalContext(), c.getCategory(), c.getSubcategory(), c.getRiskLevel(), c.getStatus(),
                c.getCreatedAt(), c.getUpdatedAt(),
                detail.attachments().stream().map(AttachmentResponse::from).toList(),
                detail.history().stream().map(StateHistoryResponse::from).toList());
    }
}
