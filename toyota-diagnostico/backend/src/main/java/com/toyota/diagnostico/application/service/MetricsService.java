package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.TechnicalCase;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Métricas reales del tablero. Reutiliza el mismo alcance que el listado de incidencias, de modo que
 * cada rol cuenta únicamente lo que puede ver (técnico: las suyas; especialista: las escaladas;
 * supervisor: las de su planta).
 */
@Service
public class MetricsService {

    private static final int RECENT = 10;

    private final TechnicalCaseService cases;

    public MetricsService(TechnicalCaseService cases) {
        this.cases = cases;
    }

    public DashboardMetrics dashboard(AuthUser actor) {
        var one = PageRequest.of(0, 1);
        long total = cases.list(actor, new CaseFilter(null, null, null, null, null), one).getTotalElements();
        Map<CaseStatus, Long> byStatus = new EnumMap<>(CaseStatus.class);
        for (CaseStatus status : CaseStatus.values()) {
            byStatus.put(status,
                    cases.list(actor, new CaseFilter(null, status, null, null, null), one).getTotalElements());
        }
        List<TechnicalCase> recent = cases.list(actor, new CaseFilter(null, null, null, null, null),
                PageRequest.of(0, RECENT, Sort.by(Sort.Direction.DESC, "updatedAt"))).getContent();
        return new DashboardMetrics(total, byStatus, recent);
    }
}
