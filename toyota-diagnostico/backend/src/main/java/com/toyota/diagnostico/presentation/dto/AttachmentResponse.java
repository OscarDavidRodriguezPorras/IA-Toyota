package com.toyota.diagnostico.presentation.dto;

import com.toyota.diagnostico.domain.model.Attachment;

import java.time.Instant;
import java.util.UUID;

public record AttachmentResponse(UUID id, String fileName, String mimeType, long sizeBytes, Instant createdAt) {

    public static AttachmentResponse from(Attachment a) {
        return new AttachmentResponse(a.getId(), a.getFileName(), a.getMimeType(), a.getSizeBytes(),
                a.getCreatedAt());
    }
}
