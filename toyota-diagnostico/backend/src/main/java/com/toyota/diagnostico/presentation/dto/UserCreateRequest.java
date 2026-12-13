package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Set;
import java.util.UUID;

public record UserCreateRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{3,80}$",
                message = "debe tener de 3 a 80 caracteres: letras, números, punto, guion o guion bajo") String username,
        @NotBlank @Email @Size(max = 160) String email,
        @NotBlank @Size(max = 160) String fullName,
        @NotBlank @Size(min = 12, max = 64) String password,
        @NotEmpty Set<@NotBlank String> roles,
        Set<UUID> plantIds,
        Set<UUID> assetIds) {
}
