package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.TechnicalCase;

import java.util.List;
import java.util.Map;

public record DashboardMetrics(long total, Map<CaseStatus, Long> byStatus, List<TechnicalCase> recent) {
}
