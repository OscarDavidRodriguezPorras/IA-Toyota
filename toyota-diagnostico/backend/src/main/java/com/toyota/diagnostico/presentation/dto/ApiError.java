package com.toyota.diagnostico.presentation.dto;

import java.time.Instant;
import java.util.List;

public record ApiError(Instant timestamp, int status, String code, String message,
                       String correlationId, List<String> details) {
}
