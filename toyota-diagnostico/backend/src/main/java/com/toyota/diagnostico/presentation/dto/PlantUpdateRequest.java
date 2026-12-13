package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PlantUpdateRequest(
        @NotBlank @Size(max = 160) String name,
        @Size(max = 255) String location,
        @NotNull Boolean active) {
}
