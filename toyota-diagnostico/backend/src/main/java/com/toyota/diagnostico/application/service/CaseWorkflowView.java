package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.domain.model.CaseAssignment;
import com.toyota.diagnostico.domain.model.ReopenRequest;
import com.toyota.diagnostico.domain.model.TechnicalOpinion;

import java.util.List;

public record CaseWorkflowView(List<TechnicalOpinion> opinions, CaseAssignment assignment,
                               List<ReopenRequest> reopenRequests) {
}
