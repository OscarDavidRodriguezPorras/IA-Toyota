package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.domain.model.DocumentStatus;
import com.toyota.diagnostico.domain.model.DocumentType;

import java.util.UUID;

public record DocumentFilter(String q, DocumentStatus status, DocumentType docType, UUID plantId,
                             String equipmentFamily, String language) {
}
