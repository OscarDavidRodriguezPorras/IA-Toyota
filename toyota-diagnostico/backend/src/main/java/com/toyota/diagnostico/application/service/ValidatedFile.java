package com.toyota.diagnostico.application.service;

public record ValidatedFile(String originalName, String mimeType, String extension, byte[] content, String sha256) {
}
