package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.domain.model.DocumentType;

import java.time.LocalDate;
import java.util.UUID;

public record DocumentData(String code, String title, DocumentType docType, UUID plantId, String equipmentFamily,
                           String manufacturer, String compatibleModel, String language,
                           LocalDate effectiveDate, LocalDate expiryDate, String provenance) {
}
