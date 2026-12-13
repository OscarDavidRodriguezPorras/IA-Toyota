package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.DocumentFilter;
import com.toyota.diagnostico.application.service.DocumentService;
import com.toyota.diagnostico.application.support.Paging;
import com.toyota.diagnostico.domain.model.DocumentStatus;
import com.toyota.diagnostico.domain.model.DocumentType;
import com.toyota.diagnostico.presentation.dto.DocumentRequest;
import com.toyota.diagnostico.presentation.dto.DocumentResponse;
import com.toyota.diagnostico.presentation.dto.DocumentVersionResponse;
import com.toyota.diagnostico.presentation.dto.PageResponse;
import com.toyota.diagnostico.presentation.dto.ReasonRequest;
import com.toyota.diagnostico.presentation.dto.VersionRequest;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/documents")
@Tag(name = "Documentos (metadatos)")
public class DocumentController {

    private final DocumentService service;

    public DocumentController(DocumentService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<DocumentResponse> list(@AuthenticationPrincipal AuthUser actor,
                                               @RequestParam(required = false) String q,
                                               @RequestParam(required = false) DocumentStatus status,
                                               @RequestParam(required = false) DocumentType docType,
                                               @RequestParam(required = false) UUID plantId,
                                               @RequestParam(required = false) String equipmentFamily,
                                               @RequestParam(required = false) String language,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               @RequestParam(required = false) String sortBy,
                                               @RequestParam(defaultValue = "asc") String direction) {
        var pageable = Paging.of(page, size, sortBy, direction, DocumentService.SORT_FIELDS, "code");
        var filter = new DocumentFilter(q, status, docType, plantId, equipmentFamily, language);
        return PageResponse.from(service.list(actor, filter, pageable), DocumentResponse::from);
    }

    @GetMapping("/{id}")
    public DocumentResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return DocumentResponse.from(service.get(actor, id));
    }

    /** Registra los metadatos en estado BORRADOR. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse register(@AuthenticationPrincipal AuthUser actor,
                                     @Valid @RequestBody DocumentRequest request) {
        return DocumentResponse.from(service.register(actor, request.toData()));
    }

    @PutMapping("/{id}")
    public DocumentResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                   @Valid @RequestBody DocumentRequest request) {
        return DocumentResponse.from(service.update(actor, id, request.toData()));
    }

    @PostMapping("/{id}/submit")
    public DocumentResponse submit(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return DocumentResponse.from(service.submit(actor, id));
    }

    @PostMapping("/{id}/approve")
    public DocumentResponse approve(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return DocumentResponse.from(service.approve(actor, id));
    }

    @PostMapping("/{id}/return")
    public DocumentResponse returnToDraft(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                          @Valid @RequestBody ReasonRequest request) {
        return DocumentResponse.from(service.returnToDraft(actor, id, request.reason()));
    }

    @PostMapping("/{id}/obsolete")
    public DocumentResponse obsolete(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return DocumentResponse.from(service.obsolete(actor, id));
    }

    @PostMapping("/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse addVersion(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                       @Valid @RequestBody(required = false) VersionRequest request) {
        return DocumentResponse.from(service.addVersion(actor, id, request == null ? null : request.changeNote()));
    }

    @GetMapping("/{id}/versions")
    public List<DocumentVersionResponse> versions(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return service.versionsOf(actor, id).stream().map(DocumentVersionResponse::from).toList();
    }
}
