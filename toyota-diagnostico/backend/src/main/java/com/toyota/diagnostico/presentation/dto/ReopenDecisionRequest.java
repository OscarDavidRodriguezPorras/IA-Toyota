package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.Size;

public record ReopenDecisionRequest(@Size(max = 1000) String note) {
}
