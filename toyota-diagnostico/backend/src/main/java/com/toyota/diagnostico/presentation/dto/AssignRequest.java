package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AssignRequest(@NotNull UUID assigneeId, @Size(max = 500) String note) {
}
