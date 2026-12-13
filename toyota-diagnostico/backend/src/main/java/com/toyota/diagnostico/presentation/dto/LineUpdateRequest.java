package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record LineUpdateRequest(
        @NotBlank @Size(max = 160) String name,
        @NotNull Boolean active) {
}
