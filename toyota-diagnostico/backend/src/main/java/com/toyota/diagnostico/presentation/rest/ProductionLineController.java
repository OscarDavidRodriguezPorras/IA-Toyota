package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.ProductionLineService;
import com.toyota.diagnostico.application.support.Paging;
import com.toyota.diagnostico.presentation.dto.LineCreateRequest;
import com.toyota.diagnostico.presentation.dto.LineResponse;
import com.toyota.diagnostico.presentation.dto.LineUpdateRequest;
import com.toyota.diagnostico.presentation.dto.PageResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/production-lines")
@Tag(name = "Líneas de producción")
public class ProductionLineController {

    private final ProductionLineService service;

    public ProductionLineController(ProductionLineService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<LineResponse> list(@AuthenticationPrincipal AuthUser actor,
                                           @RequestParam(required = false) UUID plantId,
                                           @RequestParam(required = false) String q,
                                           @RequestParam(required = false) Boolean active,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size,
                                           @RequestParam(required = false) String sortBy,
                                           @RequestParam(defaultValue = "asc") String direction) {
        var pageable = Paging.of(page, size, sortBy, direction, ProductionLineService.SORT_FIELDS, "code");
        return PageResponse.from(service.list(actor, plantId, q, active, pageable), LineResponse::from);
    }

    @GetMapping("/{id}")
    public LineResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return LineResponse.from(service.get(actor, id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LineResponse create(@AuthenticationPrincipal AuthUser actor,
                               @Valid @RequestBody LineCreateRequest request) {
        return LineResponse.from(service.create(actor, request.plantId(), request.code(), request.name()));
    }

    @PutMapping("/{id}")
    public LineResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                               @Valid @RequestBody LineUpdateRequest request) {
        return LineResponse.from(service.update(actor, id, request.name(), request.active()));
    }

    /** Baja lógica (desactiva la línea). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        service.deactivate(actor, id);
    }
}
