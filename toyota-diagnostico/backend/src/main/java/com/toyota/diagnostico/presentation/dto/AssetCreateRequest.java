package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AssetCreateRequest(
        @NotNull UUID lineId,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{2,40}$",
                message = "debe tener de 2 a 40 caracteres: letras, números, punto, guion o guion bajo") String code,
        @NotBlank @Size(max = 160) String name,
        @NotBlank @Size(max = 120) String equipmentFamily) {
}
