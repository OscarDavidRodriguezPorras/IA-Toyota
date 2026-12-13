package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OpinionRequest(@NotBlank @Size(min = 20, max = 4000) String content) {
}
