package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.Size;

public record OptionalReasonRequest(@Size(max = 1000) String reason) {
}
