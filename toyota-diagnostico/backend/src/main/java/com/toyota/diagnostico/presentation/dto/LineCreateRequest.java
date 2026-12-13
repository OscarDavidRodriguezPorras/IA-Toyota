package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record LineCreateRequest(
        @NotNull UUID plantId,
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{2,30}$",
                message = "debe tener de 2 a 30 caracteres: letras, números, punto, guion o guion bajo") String code,
        @NotBlank @Size(max = 160) String name) {
}
