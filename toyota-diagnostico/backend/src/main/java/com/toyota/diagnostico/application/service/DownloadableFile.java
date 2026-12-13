package com.toyota.diagnostico.application.service;

import java.nio.file.Path;

public record DownloadableFile(Path path, String fileName, String mimeType, long sizeBytes) {
}
