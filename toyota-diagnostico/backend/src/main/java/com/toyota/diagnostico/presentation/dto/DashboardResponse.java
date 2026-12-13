package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.application.service.DashboardMetrics;
import com.toyota.diagnostico.domain.model.CaseStatus;

import java.util.List;
import java.util.Map;

public record DashboardResponse(long total, Map<CaseStatus, Long> byStatus, List<CaseSummaryResponse> recent) {

    public static DashboardResponse from(DashboardMetrics metrics) {
        return new DashboardResponse(metrics.total(), metrics.byStatus(),
                metrics.recent().stream().map(CaseSummaryResponse::from).toList());
    }
}
