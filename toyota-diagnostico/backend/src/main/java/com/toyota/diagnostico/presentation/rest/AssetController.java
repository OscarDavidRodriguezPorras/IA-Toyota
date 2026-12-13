package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.AssetService;
import com.toyota.diagnostico.application.support.Paging;
import com.toyota.diagnostico.presentation.dto.AssetCreateRequest;
import com.toyota.diagnostico.presentation.dto.AssetResponse;
import com.toyota.diagnostico.presentation.dto.AssetUpdateRequest;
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
@RequestMapping("/api/v1/assets")
@Tag(name = "Activos")
public class AssetController {

    private final AssetService service;

    public AssetController(AssetService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<AssetResponse> list(@AuthenticationPrincipal AuthUser actor,
                                            @RequestParam(required = false) UUID plantId,
                                            @RequestParam(required = false) UUID lineId,
                                            @RequestParam(required = false) String q,
                                            @RequestParam(required = false) Boolean active,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            @RequestParam(required = false) String sortBy,
                                            @RequestParam(defaultValue = "asc") String direction) {
        var pageable = Paging.of(page, size, sortBy, direction, AssetService.SORT_FIELDS, "code");
        return PageResponse.from(service.list(actor, plantId, lineId, q, active, pageable), AssetResponse::from);
    }

    @GetMapping("/{id}")
    public AssetResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return AssetResponse.from(service.get(actor, id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssetResponse create(@AuthenticationPrincipal AuthUser actor,
                                @Valid @RequestBody AssetCreateRequest request) {
        return AssetResponse.from(service.create(actor, request.lineId(), request.code(),
                request.name(), request.equipmentFamily()));
    }

    @PutMapping("/{id}")
    public AssetResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                @Valid @RequestBody AssetUpdateRequest request) {
        return AssetResponse.from(service.update(actor, id, request.name(), request.equipmentFamily(),
                request.active()));
    }

    /** Baja lógica (desactiva el activo). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        service.deactivate(actor, id);
    }
}
