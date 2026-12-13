package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.PlantService;
import com.toyota.diagnostico.application.support.Paging;
import com.toyota.diagnostico.presentation.dto.PageResponse;
import com.toyota.diagnostico.presentation.dto.PlantCreateRequest;
import com.toyota.diagnostico.presentation.dto.PlantResponse;
import com.toyota.diagnostico.presentation.dto.PlantUpdateRequest;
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
@RequestMapping("/api/v1/plants")
@Tag(name = "Plantas")
public class PlantController {

    private final PlantService service;

    public PlantController(PlantService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<PlantResponse> list(@AuthenticationPrincipal AuthUser actor,
                                            @RequestParam(required = false) String q,
                                            @RequestParam(required = false) Boolean active,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size,
                                            @RequestParam(required = false) String sortBy,
                                            @RequestParam(defaultValue = "asc") String direction) {
        var pageable = Paging.of(page, size, sortBy, direction, PlantService.SORT_FIELDS, "code");
        return PageResponse.from(service.list(actor, q, active, pageable), PlantResponse::from);
    }

    @GetMapping("/{id}")
    public PlantResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return PlantResponse.from(service.get(actor, id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PlantResponse create(@AuthenticationPrincipal AuthUser actor,
                                @Valid @RequestBody PlantCreateRequest request) {
        return PlantResponse.from(service.create(actor, request.code(), request.name(), request.location()));
    }

    @PutMapping("/{id}")
    public PlantResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                @Valid @RequestBody PlantUpdateRequest request) {
        return PlantResponse.from(service.update(actor, id, request.name(), request.location(), request.active()));
    }

    /** Baja lógica (desactiva la planta). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        service.deactivate(actor, id);
    }
}
