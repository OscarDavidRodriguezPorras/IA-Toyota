package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.application.service.CaseWorkflowView;

import java.util.List;

public record WorkflowResponse(List<OpinionResponse> opinions, AssignmentResponse assignment,
                               List<ReopenRequestResponse> reopenRequests) {

    public static WorkflowResponse from(CaseWorkflowView view) {
        return new WorkflowResponse(
                view.opinions().stream().map(OpinionResponse::from).toList(),
                view.assignment() == null ? null : AssignmentResponse.from(view.assignment()),
                view.reopenRequests().stream().map(ReopenRequestResponse::from).toList());
    }
}
