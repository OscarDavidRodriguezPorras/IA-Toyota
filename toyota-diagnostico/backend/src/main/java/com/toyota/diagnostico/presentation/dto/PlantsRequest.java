package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotNull;

import java.util.Set;
import java.util.UUID;

public record PlantsRequest(@NotNull Set<@NotNull UUID> plantIds) {
}
