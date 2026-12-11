package com.toyota.diagnostico.application.security;

import com.toyota.diagnostico.domain.model.Role;
import com.toyota.diagnostico.domain.model.User;

import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Usuario autenticado, reconstruido en cada petición desde la base de datos.
 * Nunca se toman roles ni permisos del cliente.
 */
public record AuthUser(UUID id, String username, String fullName, String email,
                       Set<String> roles, Set<UUID> plantIds, Set<UUID> assetIds) {

    public static AuthUser from(User user) {
        return new AuthUser(
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getEmail(),
                user.getRoles().stream().map(Role::getName).collect(Collectors.toUnmodifiableSet()),
                Set.copyOf(user.getPlantIds()),
                Set.copyOf(user.getAssetIds()));
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public String roleLabel() {
        return roles.stream().sorted().collect(Collectors.joining(","));
    }

    public boolean canAccessPlant(UUID plantId) {
        return plantIds.contains(plantId);
    }

    /** Sin activos asignados: todos los activos de sus plantas. Con activos asignados: solo esos. */
    public boolean canAccessAsset(UUID plantId, UUID assetId) {
        return plantIds.contains(plantId) && (assetIds.isEmpty() || assetIds.contains(assetId));
    }
}
