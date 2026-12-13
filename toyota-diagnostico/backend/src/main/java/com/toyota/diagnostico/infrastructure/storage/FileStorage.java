package com.toyota.diagnostico.infrastructure.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * Almacén de adjuntos en disco. El nombre en disco lo genera el servidor (UUID + extensión
 * derivada del contenido real); el nombre que envía el cliente nunca forma parte de la ruta.
 */
@Component
public class FileStorage {

    private final Path root;

    public FileStorage(@Value("${app.storage.path:./uploads}") String path) {
        this.root = Path.of(path).toAbsolutePath().normalize();
    }

    /** Guarda el contenido y devuelve la ruta relativa a la raíz del almacén. */
    public String store(byte[] content, String extension) throws IOException {
        String relative = LocalDate.now(ZoneOffset.UTC).getYear() + "/" + UUID.randomUUID() + "." + extension;
        Path target = resolve(relative);
        Files.createDirectories(target.getParent());
        Files.write(target, content, StandardOpenOption.CREATE_NEW);
        return relative;
    }

    public Path resolve(String relative) {
        Path resolved = root.resolve(relative).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("Ruta de almacenamiento no permitida");
        }
        return resolved;
    }

    public void deleteQuietly(String relative) {
        try {
            Files.deleteIfExists(resolve(relative));
        } catch (IOException | RuntimeException ignored) {
            // limpieza de mejor esfuerzo
        }
    }
}
