package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.RiskLevel;

import java.util.UUID;

public record CaseFilter(String q, CaseStatus status, UUID plantId, String category, RiskLevel riskLevel) {
}
