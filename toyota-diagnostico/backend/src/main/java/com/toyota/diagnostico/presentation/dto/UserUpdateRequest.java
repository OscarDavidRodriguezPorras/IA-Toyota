package com.toyota.diagnostico.presentation.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UserUpdateRequest(
        @NotBlank @Email @Size(max = 160) String email,
        @NotBlank @Size(max = 160) String fullName,
        @NotNull Boolean enabled) {
}
