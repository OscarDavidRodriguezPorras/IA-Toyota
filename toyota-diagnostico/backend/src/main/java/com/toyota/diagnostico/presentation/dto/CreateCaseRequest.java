package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateCaseRequest(
        @NotNull UUID plantId,
        @NotNull UUID lineId,
        @NotNull UUID assetId,
        @Size(max = 120) String equipmentFamily,
        @NotBlank @Size(min = 15, max = 4000) String symptoms,
        @Size(max = 4000) String operationalContext) {
}
