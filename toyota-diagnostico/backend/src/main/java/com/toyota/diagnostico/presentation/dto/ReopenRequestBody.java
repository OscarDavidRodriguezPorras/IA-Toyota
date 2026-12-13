package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ReopenRequestBody(@NotBlank @Size(min = 20, max = 1000) String justification) {
}
