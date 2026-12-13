package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AssetUpdateRequest(
        @NotBlank @Size(max = 160) String name,
        @NotBlank @Size(max = 120) String equipmentFamily,
        @NotNull Boolean active) {
}
