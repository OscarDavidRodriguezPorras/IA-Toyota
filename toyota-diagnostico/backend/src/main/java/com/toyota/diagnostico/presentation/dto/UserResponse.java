package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.Role;
import com.toyota.diagnostico.domain.model.User;

import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

public record UserResponse(UUID id, String username, String email, String fullName, boolean enabled,
                           Set<String> roles, Set<UUID> plantIds, Set<UUID> assetIds,
                           Instant createdAt, Instant updatedAt) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getEmail(), u.getFullName(), u.isEnabled(),
                u.getRoles().stream().map(Role::getName).collect(Collectors.toCollection(TreeSet::new)),
                Set.copyOf(u.getPlantIds()), Set.copyOf(u.getAssetIds()),
                u.getCreatedAt(), u.getUpdatedAt());
    }
}
