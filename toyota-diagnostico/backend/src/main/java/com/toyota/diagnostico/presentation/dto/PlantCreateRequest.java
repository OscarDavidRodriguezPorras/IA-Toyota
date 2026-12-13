package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record PlantCreateRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{2,30}$",
                message = "debe tener de 2 a 30 caracteres: letras, números, punto, guion o guion bajo") String code,
        @NotBlank @Size(max = 160) String name,
        @Size(max = 255) String location) {
}
