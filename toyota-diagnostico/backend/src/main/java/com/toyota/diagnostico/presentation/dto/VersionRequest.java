package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.Size;

public record VersionRequest(@Size(max = 500) String changeNote) {
}
