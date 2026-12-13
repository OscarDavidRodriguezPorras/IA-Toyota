package com.toyota.diagnostico.presentation.rest;

import com.toyota.diagnostico.application.security.AuthUser;
import com.toyota.diagnostico.application.service.UserAdminService;
import com.toyota.diagnostico.application.support.Paging;
import com.toyota.diagnostico.presentation.dto.AssetsRequest;
import com.toyota.diagnostico.presentation.dto.PageResponse;
import com.toyota.diagnostico.presentation.dto.PasswordResetRequest;
import com.toyota.diagnostico.presentation.dto.PlantsRequest;
import com.toyota.diagnostico.presentation.dto.RolesRequest;
import com.toyota.diagnostico.presentation.dto.UserCreateRequest;
import com.toyota.diagnostico.presentation.dto.UserResponse;
import com.toyota.diagnostico.presentation.dto.UserUpdateRequest;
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
@RequestMapping("/api/v1/users")
@Tag(name = "Usuarios (administración)")
public class UserAdminController {

    private final UserAdminService service;

    public UserAdminController(UserAdminService service) {
        this.service = service;
    }

    @GetMapping
    public PageResponse<UserResponse> list(@AuthenticationPrincipal AuthUser actor,
                                           @RequestParam(required = false) String q,
                                           @RequestParam(required = false) Boolean enabled,
                                           @RequestParam(required = false) String role,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "20") int size,
                                           @RequestParam(required = false) String sortBy,
                                           @RequestParam(defaultValue = "asc") String direction) {
        var pageable = Paging.of(page, size, sortBy, direction, UserAdminService.SORT_FIELDS, "username");
        return PageResponse.from(service.list(actor, q, enabled, role, pageable), UserResponse::from);
    }

    @GetMapping("/{id}")
    public UserResponse get(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        return UserResponse.from(service.get(actor, id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@AuthenticationPrincipal AuthUser actor,
                               @Valid @RequestBody UserCreateRequest request) {
        return UserResponse.from(service.create(actor, request.username(), request.email(), request.fullName(),
                request.password(), request.roles(), request.plantIds(), request.assetIds()));
    }

    @PutMapping("/{id}")
    public UserResponse update(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                               @Valid @RequestBody UserUpdateRequest request) {
        return UserResponse.from(service.update(actor, id, request.email(), request.fullName(), request.enabled()));
    }

    /** Baja lógica (deshabilita al usuario). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disable(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id) {
        service.disable(actor, id);
    }

    @PutMapping("/{id}/roles")
    public UserResponse setRoles(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                 @Valid @RequestBody RolesRequest request) {
        return UserResponse.from(service.setRoles(actor, id, request.roles()));
    }

    @PutMapping("/{id}/plants")
    public UserResponse setPlants(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                  @Valid @RequestBody PlantsRequest request) {
        return UserResponse.from(service.setPlants(actor, id, request.plantIds()));
    }

    @PutMapping("/{id}/assets")
    public UserResponse setAssets(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                                  @Valid @RequestBody AssetsRequest request) {
        return UserResponse.from(service.setAssets(actor, id, request.assetIds()));
    }

    @PutMapping("/{id}/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(@AuthenticationPrincipal AuthUser actor, @PathVariable UUID id,
                              @Valid @RequestBody PasswordResetRequest request) {
        service.resetPassword(actor, id, request.newPassword());
    }
}
