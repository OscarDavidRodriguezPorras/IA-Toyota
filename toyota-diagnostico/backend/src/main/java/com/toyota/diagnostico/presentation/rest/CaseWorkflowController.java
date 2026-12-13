package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.CaseWorkflowService;
import com.toyota.diagnostico.presentation.dto.AssignRequest;
import com.toyota.diagnostico.presentation.dto.AssignmentResponse;
import com.toyota.diagnostico.presentation.dto.CaseDetailResponse;
import com.toyota.diagnostico.presentation.dto.OpinionRequest;
import com.toyota.diagnostico.presentation.dto.OpinionResponse;
import com.toyota.diagnostico.presentation.dto.OptionalReasonRequest;
import com.toyota.diagnostico.presentation.dto.ReasonRequest;
import com.toyota.diagnostico.presentation.dto.ReopenDecisionRequest;
import com.toyota.diagnostico.presentation.dto.ReopenRequestBody;
import com.toyota.diagnostico.presentation.dto.ReopenRequestResponse;
import com.toyota.diagnostico.presentation.dto.WorkflowResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/technical-queries/{id}")
@Tag(name = "Flujo de revisión técnica")
public class CaseWorkflowController {

    private final CaseWorkflowService service;

    public CaseWorkflowController(CaseWorkflowService service) {
        this.service = service;
    }

    @PostMapping("/review/start")
    public CaseDetailResponse startReview(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                          @Valid @RequestBody(required = false) OptionalReasonRequest request) {
        return CaseDetailResponse.from(service.startReview(actor, id, request == null ? null : request.reason()));
    }

    @PostMapping("/opinions")
    @ResponseStatus(HttpStatus.CREATED)
    public OpinionResponse registerOpinion(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                           @Valid @RequestBody OpinionRequest request) {
        return OpinionResponse.from(service.registerOpinion(actor, id, request.content()));
    }

    @PostMapping("/resolve")
    public CaseDetailResponse resolve(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                      @Valid @RequestBody ReasonRequest request) {
        return CaseDetailResponse.from(service.resolve(actor, id, request.reason()));
    }

    @PostMapping("/close")
    public CaseDetailResponse close(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                    @Valid @RequestBody ReasonRequest request) {
        return CaseDetailResponse.from(service.close(actor, id, request.reason()));
    }

    @PostMapping("/reopen-requests")
    @ResponseStatus(HttpStatus.CREATED)
    public ReopenRequestResponse requestReopen(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                               @Valid @RequestBody ReopenRequestBody request) {
        return ReopenRequestResponse.from(service.requestReopen(actor, id, request.justification()));
    }

    @PostMapping("/reopen-requests/{requestId}/approve")
    public ReopenRequestResponse approveReopen(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                               @PathVariable UUID requestId,
                                               @Valid @RequestBody(required = false) ReopenDecisionRequest request) {
        return ReopenRequestResponse.from(
                service.decideReopen(actor, id, requestId, true, request == null ? null : request.note()));
    }

    @PostMapping("/reopen-requests/{requestId}/reject")
    public ReopenRequestResponse rejectReopen(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                              @PathVariable UUID requestId,
                                              @Valid @RequestBody ReopenDecisionRequest request) {
        return ReopenRequestResponse.from(service.decideReopen(actor, id, requestId, false, request.note()));
    }

    @PostMapping("/assignments")
    @ResponseStatus(HttpStatus.CREATED)
    public AssignmentResponse reassign(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                       @Valid @RequestBody AssignRequest request) {
        return AssignmentResponse.from(service.reassign(actor, id, request.assigneeId(), request.note()));
    }

    @GetMapping("/workflow")
    public WorkflowResponse workflow(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return WorkflowResponse.from(service.workflowOf(actor, id));
    }
}
