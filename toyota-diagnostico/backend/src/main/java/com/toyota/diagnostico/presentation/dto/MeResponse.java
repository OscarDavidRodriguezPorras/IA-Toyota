package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.application.security.AuthUser;

import java.util.Set;
import java.util.UUID;

public record MeResponse(UUID id, String username, String fullName, String email,
                         Set<String> roles, Set<UUID> plantIds, Set<UUID> assetIds) {

    public static MeResponse from(AuthUser user) {
        return new MeResponse(user.id(), user.username(), user.fullName(), user.email(),
                user.roles(), user.plantIds(), user.assetIds());
    }
}
