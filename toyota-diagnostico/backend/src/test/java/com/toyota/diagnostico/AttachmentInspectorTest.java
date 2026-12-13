package com.toyota.diagnostico;

import com.toyota.diagnostico.application.exception.InvalidRequestException;
import com.toyota.diagnostico.application.service.AttachmentInspector;
import com.toyota.diagnostico.application.service.UploadedFile;
import com.toyota.diagnostico.application.service.ValidatedFile;
import com.toyota.diagnostico.domain.model.DocumentStatus;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pruebas unitarias (sin Spring ni base de datos) de las reglas de adjuntos y de estados documentales. */
class AttachmentInspectorTest {

    private final AttachmentInspector inspector = new AttachmentInspector();

    private static byte[] png() {
        byte[] bytes = new byte[64];
        byte[] signature = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        System.arraycopy(signature, 0, bytes, 0, signature.length);
        return bytes;
    }

    private static byte[] jpeg() {
        byte[] bytes = new byte[64];
        bytes[0] = (byte) 0xFF;
        bytes[1] = (byte) 0xD8;
        bytes[2] = (byte) 0xFF;
        return bytes;
    }

    private static byte[] pdf() {
        return "%PDF-1.7\n%contenido de prueba".getBytes(StandardCharsets.US_ASCII);
    }

    @Test
    void aceptaPdfJpgYPngPorSuContenido() {
        List<ValidatedFile> result = inspector.inspect(List.of(
                new UploadedFile("manual.pdf", pdf()),
                new UploadedFile("foto.JPEG", jpeg()),
                new UploadedFile("captura.png", png())));
        assertEquals("application/pdf", result.get(0).mimeType());
        assertEquals("image/jpeg", result.get(1).mimeType());
        assertEquals("image/png", result.get(2).mimeType());
        assertEquals(64, result.get(0).sha256().length());
    }

    @Test
    void rechazaContenidoQueNoEsPdfJpgNiPngAunqueLaExtensionSeaValida() {
        byte[] script = "echo hola".getBytes(StandardCharsets.US_ASCII);
        assertThrows(InvalidRequestException.class,
                () -> inspector.inspect(List.of(new UploadedFile("informe.pdf", script))));
        byte[] executable = {'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00};
        assertThrows(InvalidRequestException.class,
                () -> inspector.inspect(List.of(new UploadedFile("foto.png", executable))));
    }

    @Test
    void rechazaExtensionQueNoCoincideConElContenido() {
        assertThrows(InvalidRequestException.class,
                () -> inspector.inspect(List.of(new UploadedFile("datos.pdf", png()))));
        assertThrows(InvalidRequestException.class,
                () -> inspector.inspect(List.of(new UploadedFile("sin-extension", png()))));
        assertThrows(InvalidRequestException.class,
                () -> inspector.inspect(List.of(new UploadedFile("programa.exe", png()))));
    }

    @Test
    void rechazaArchivosVaciosDemasiadosGrandesOEnExceso() {
        assertThrows(InvalidRequestException.class,
                () -> inspector.inspect(List.of(new UploadedFile("a.png", new byte[0]))));

        byte[] big = new byte[AttachmentInspector.MAX_BYTES + 1];
        System.arraycopy(png(), 0, big, 0, 8);
        assertThrows(InvalidRequestException.class,
                () -> inspector.inspect(List.of(new UploadedFile("grande.png", big))));

        List<UploadedFile> four = List.of(new UploadedFile("a.png", png()), new UploadedFile("b.png", png()),
                new UploadedFile("c.png", png()), new UploadedFile("d.png", png()));
        assertThrows(InvalidRequestException.class, () -> inspector.inspect(four));
    }

    @Test
    void elNombreSeReduceAlNombreBaseYSeLimpia() {
        ValidatedFile file = inspector.inspect(List.of(new UploadedFile("../../etc/pas swd;.png", png()))).get(0);
        assertEquals("pas swd_.png", file.originalName());
        assertFalse(file.originalName().contains("/"));
    }

    @Test
    void sinAdjuntosNoHayNadaQueValidar() {
        assertTrue(inspector.inspect(null).isEmpty());
        assertTrue(inspector.inspect(List.of()).isEmpty());
    }

    @Test
    void estadosDocumentales() {
        assertTrue(DocumentStatus.canTransition(DocumentStatus.BORRADOR, DocumentStatus.EN_REVISION));
        assertTrue(DocumentStatus.canTransition(DocumentStatus.EN_REVISION, DocumentStatus.VIGENTE));
        assertTrue(DocumentStatus.canTransition(DocumentStatus.EN_REVISION, DocumentStatus.BORRADOR));
        assertTrue(DocumentStatus.canTransition(DocumentStatus.VIGENTE, DocumentStatus.OBSOLETO));
        assertFalse(DocumentStatus.canTransition(DocumentStatus.BORRADOR, DocumentStatus.VIGENTE));
        assertFalse(DocumentStatus.canTransition(DocumentStatus.OBSOLETO, DocumentStatus.VIGENTE));
        assertFalse(DocumentStatus.canTransition(DocumentStatus.VIGENTE, DocumentStatus.BORRADOR));
    }
}
