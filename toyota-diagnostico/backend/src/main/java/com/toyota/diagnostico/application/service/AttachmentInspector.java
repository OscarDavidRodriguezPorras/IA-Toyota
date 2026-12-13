package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.InvalidRequestException;
import com.toyota.diagnostico.application.support.HashUtil;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * Valida los adjuntos: máximo 3 archivos de hasta 10 MB y solo PDF, JPG o PNG. El tipo se determina
 * por el contenido (firma de bytes), no por la extensión ni por el Content-Type declarado por el cliente.
 */
@Component
public class AttachmentInspector {

    public static final int MAX_FILES = 3;
    public static final int MAX_BYTES = 10 * 1024 * 1024;

    public List<ValidatedFile> inspect(List<UploadedFile> uploads) {
        if (uploads == null || uploads.isEmpty()) {
            return List.of();
        }
        if (uploads.size() > MAX_FILES) {
            throw new InvalidRequestException("Se permiten como máximo " + MAX_FILES + " archivos por incidencia");
        }
        List<ValidatedFile> result = new ArrayList<>();
        for (UploadedFile upload : uploads) {
            result.add(inspectOne(upload));
        }
        return result;
    }

    private ValidatedFile inspectOne(UploadedFile upload) {
        byte[] content = upload.content();
        if (content == null || content.length == 0) {
            throw new InvalidRequestException("Hay un archivo vacío");
        }
        if (content.length > MAX_BYTES) {
            throw new InvalidRequestException("Cada archivo debe pesar como máximo 10 MB");
        }
        String name = sanitizeName(upload.filename());
        String declaredExtension = extensionOf(name);

        String mime;
        String extension;
        if (isPdf(content)) {
            mime = "application/pdf";
            extension = "pdf";
        } else if (isJpeg(content)) {
            mime = "image/jpeg";
            extension = "jpg";
        } else if (isPng(content)) {
            mime = "image/png";
            extension = "png";
        } else {
            throw new InvalidRequestException("Formato no permitido: solo se aceptan archivos PDF, JPG o PNG");
        }
        if (!extensionMatches(declaredExtension, extension)) {
            throw new InvalidRequestException("La extensión del archivo no coincide con su contenido");
        }
        return new ValidatedFile(name, mime, extension, content, sha256(content));
    }

    private static boolean extensionMatches(String declared, String detected) {
        return switch (detected) {
            case "pdf" -> declared.equals("pdf");
            case "jpg" -> declared.equals("jpg") || declared.equals("jpeg");
            case "png" -> declared.equals("png");
            default -> false;
        };
    }

    private static boolean isPdf(byte[] b) {
        byte[] magic = "%PDF-".getBytes(StandardCharsets.US_ASCII);
        int limit = Math.min(b.length, 1024) - magic.length;
        for (int i = 0; i <= limit; i++) {
            boolean match = true;
            for (int j = 0; j < magic.length; j++) {
                if (b[i + j] != magic[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return true;
            }
        }
        return false;
    }

    private static boolean isJpeg(byte[] b) {
        return b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF;
    }

    private static boolean isPng(byte[] b) {
        int[] signature = {0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        if (b.length < signature.length) {
            return false;
        }
        for (int i = 0; i < signature.length; i++) {
            if ((b[i] & 0xFF) != signature[i]) {
                return false;
            }
        }
        return true;
    }

    /** Conserva solo el nombre base, con caracteres seguros y longitud acotada. */
    static String sanitizeName(String filename) {
        String name = filename == null ? "" : filename;
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (name.isEmpty()) {
            name = "archivo";
        }
        return name.length() > 200 ? name.substring(name.length() - 200) : name;
    }

    private static String extensionOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String sha256(byte[] content) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        } catch (NoSuchAlgorithmException e) {
            // no debería ocurrir: SHA-256 es obligatorio en toda JVM; se delega en la utilidad común
            return HashUtil.sha256Hex(new String(content, StandardCharsets.ISO_8859_1));
        }
    }
}
