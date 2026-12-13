package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.application.service.DocumentData;
import com.toyota.diagnostico.domain.model.DocumentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

/** Se usa para registrar y para editar; en la edición el código no se modifica. */
public record DocumentRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._/-]{2,60}$",
                message = "debe tener de 2 a 60 caracteres: letras, números, punto, barra, guion o guion bajo") String code,
        @NotBlank @Size(max = 255) String title,
        @NotNull DocumentType docType,
        UUID plantId,
        @Size(max = 120) String equipmentFamily,
        @Size(max = 160) String manufacturer,
        @Size(max = 160) String compatibleModel,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{2}(-[A-Za-z]{2})?$", message = "use un código de idioma como es o es-MX") String language,
        LocalDate effectiveDate,
        LocalDate expiryDate,
        @NotBlank @Size(max = 255) String provenance) {

    public DocumentData toData() {
        return new DocumentData(code, title, docType, plantId, equipmentFamily, manufacturer, compatibleModel,
                language, effectiveDate, expiryDate, provenance);
    }
}
