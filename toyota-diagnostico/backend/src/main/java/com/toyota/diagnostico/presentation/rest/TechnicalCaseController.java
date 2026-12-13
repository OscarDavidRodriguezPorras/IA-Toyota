package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.CaseDetail;
import com.toyota.diagnostico.application.service.CaseFilter;
import com.toyota.diagnostico.application.service.CreateCaseCommand;
import com.toyota.diagnostico.application.service.CreateOutcome;
import com.toyota.diagnostico.application.service.DownloadableFile;
import com.toyota.diagnostico.application.service.TechnicalCaseService;
import com.toyota.diagnostico.application.service.UploadedFile;
import com.toyota.diagnostico.application.support.Paging;
import com.toyota.diagnostico.domain.model.CaseStatus;
import com.toyota.diagnostico.domain.model.RiskLevel;
import com.toyota.diagnostico.presentation.dto.CaseDetailResponse;
import com.toyota.diagnostico.presentation.dto.CaseSummaryResponse;
import com.toyota.diagnostico.presentation.dto.CreateCaseRequest;
import com.toyota.diagnostico.presentation.dto.EscalateRequest;
import com.toyota.diagnostico.presentation.dto.FeedbackRequest;
import com.toyota.diagnostico.presentation.dto.FeedbackResponse;
import com.toyota.diagnostico.presentation.dto.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/technical-queries")
@Tag(name = "Incidencias técnicas")
public class TechnicalCaseController {

    private final TechnicalCaseService service;

    public TechnicalCaseController(TechnicalCaseService service) {
        this.service = service;
    }

    /** Creación sin adjuntos (JSON). Exige la cabecera Idempotency-Key. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CaseDetailResponse> createJson(@AuthenticationPrincipal AuthUser actor,
                                                         @RequestHeader("Idempotency-Key") String idempotencyKey,
                                                         @Valid @RequestBody CreateCaseRequest request) {
        return respond(service.create(actor, idempotencyKey, toCommand(request), List.of()));
    }

    /** Creación con adjuntos: parte "data" (JSON) y hasta 3 partes "files" (PDF, JPG o PNG, 10 MB c/u). */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CaseDetailResponse> createMultipart(
            @AuthenticationPrincipal AuthUser actor,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestPart("data") CreateCaseRequest request,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return respond(service.create(actor, idempotencyKey, toCommand(request), toUploads(files)));
    }

    @GetMapping
    public PageResponse<CaseSummaryResponse> list(@AuthenticationPrincipal AuthUser actor,
                                                  @RequestParam(required = false) String q,
                                                  @RequestParam(required = false) CaseStatus status,
                                                  @RequestParam(required = false) UUID plantId,
                                                  @RequestParam(required = false) String category,
                                                  @RequestParam(required = false) RiskLevel riskLevel,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size,
                                                  @RequestParam(required = false) String sortBy,
                                                  @RequestParam(defaultValue = "desc") String direction) {
        var pageable = Paging.of(page, size, sortBy, direction, TechnicalCaseService.SORT_FIELDS, "createdAt");
        var filter = new CaseFilter(q, status, plantId, category, riskLevel);
        return PageResponse.from(service.list(actor, filter, pageable), CaseSummaryResponse::from);
    }

    @GetMapping("/{id}")
    public CaseDetailResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return CaseDetailResponse.from(service.get(actor, id));
    }

    @PostMapping("/{id}/escalate")
    public CaseDetailResponse escalate(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                       @Valid @RequestBody EscalateRequest request) {
        CaseDetail detail = service.escalate(actor, id, request.reason());
        return CaseDetailResponse.from(detail);
    }

    @PostMapping("/{id}/feedback")
    @ResponseStatus(HttpStatus.CREATED)
    public FeedbackResponse feedback(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                     @Valid @RequestBody FeedbackRequest request) {
        return FeedbackResponse.from(service.addFeedback(actor, id, request.rating(), request.resolved(),
                request.proposedCorrection()));
    }

    @GetMapping("/{id}/attachments/{attachmentId}")
    public ResponseEntity<Resource> download(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                             @PathVariable UUID attachmentId) {
        DownloadableFile file = service.download(actor, id, attachmentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mimeType()))
                .contentLength(file.sizeBytes())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(file.fileName(), StandardCharsets.UTF_8)
                                .build().toString())
                .body(new FileSystemResource(file.path()));
    }

    private ResponseEntity<CaseDetailResponse> respond(CreateOutcome outcome) {
        CaseDetailResponse body = CaseDetailResponse.from(outcome.detail());
        if (outcome.replay()) {
            return ResponseEntity.ok().header("Idempotent-Replay", "true").body(body);
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(body);
    }

    private static CreateCaseCommand toCommand(CreateCaseRequest r) {
        return new CreateCaseCommand(r.plantId(), r.lineId(), r.assetId(), r.equipmentFamily(), r.symptoms(),
                r.operationalContext());
    }

    private static List<UploadedFile> toUploads(List<MultipartFile> files) {
        List<UploadedFile> result = new ArrayList<>();
        if (files == null) {
            return result;
        }
        for (MultipartFile file : files) {
            boolean noName = file.getOriginalFilename() == null || file.getOriginalFilename().isBlank();
            if (file.isEmpty() && noName) {
                continue; // parte vacía que algunos clientes envían cuando no se adjunta nada
            }
            try {
                result.add(new UploadedFile(file.getOriginalFilename(), file.getBytes()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        return result;
    }
}
