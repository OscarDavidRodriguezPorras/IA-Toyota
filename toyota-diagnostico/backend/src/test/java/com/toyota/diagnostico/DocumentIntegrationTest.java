package com.toyota.diagnostico;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = {
        "DB_PASSWORD=no-se-usa-con-testcontainers",
        "JWT_SECRET=0123456789abcdef0123456789abcdef0123456789abcdef",
        "BOOTSTRAP_ADMIN_USERNAME=admin.test",
        "BOOTSTRAP_ADMIN_PASSWORD=ClaveDePrueba-2026!",
        "BOOTSTRAP_ADMIN_EMAIL=admin.test@example.com",
        "app.test.marker=document-integration"
})
class DocumentIntegrationTest extends ApiTestSupport {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    private static final String DOCS = "/api/v1/documents";

    private record Fx(String admin, String docAdmin, String plantA, String techA, String techB, String auditor) {
    }

    private Fx fixture() throws Exception {
        String admin = adminToken();
        String plantA = createPlant(admin);
        String plantB = createPlant(admin);
        return new Fx(admin,
                userToken(admin, "ADMINISTRADOR_DOCUMENTAL", List.of()),
                plantA,
                userToken(admin, "TECNICO_MANTENIMIENTO", List.of(plantA)),
                userToken(admin, "TECNICO_MANTENIMIENTO", List.of(plantB)),
                userToken(admin, "AUDITOR_SEGURIDAD", List.of()));
    }

    private ObjectNode docBody(String code, String plantId) {
        ObjectNode body = mapper.createObjectNode()
                .put("code", code).put("title", "Manual de mantenimiento de prueba").put("docType", "MANUAL")
                .put("equipmentFamily", "Familia de prueba").put("manufacturer", "Fabricante de prueba")
                .put("compatibleModel", "Modelo de prueba").put("language", "es")
                .put("effectiveDate", "2026-01-01").put("provenance", "Documento de prueba de la suite automática");
        if (plantId != null) {
            body.put("plantId", plantId);
        }
        return body;
    }

    private JsonNode register(String token, ObjectNode body, int expected) throws Exception {
        return send(HttpMethod.POST, DOCS, token, body.toString(), expected);
    }

    private JsonNode approvedDoc(Fx fx, String plantId) throws Exception {
        String id = register(fx.docAdmin(), docBody("DOC-" + rnd(), plantId), 201).get("id").asText();
        send(HttpMethod.POST, DOCS + "/" + id + "/submit", fx.docAdmin(), null, 200);
        return send(HttpMethod.POST, DOCS + "/" + id + "/approve", fx.docAdmin(), null, 200);
    }

    @Test
    void registroValidacionesYPermisos() throws Exception {
        Fx fx = fixture();
        String code = "DOC-" + rnd();
        JsonNode created = register(fx.docAdmin(), docBody(code, fx.plantA()), 201);
        assertEquals("BORRADOR", created.get("status").asText());
        assertEquals(1, created.get("currentVersion").asInt());
        assertEquals(1, count("select count(*) from document_versions where document_id = ?::uuid",
                created.get("id").asText()));

        assertEquals("CONFLICT", register(fx.docAdmin(), docBody(code, fx.plantA()), 409).get("code").asText());
        register(fx.docAdmin(), docBody("DOC-" + rnd(), fx.plantA()).put("expiryDate", "2025-01-01"), 400);
        register(fx.docAdmin(), docBody("DOC-" + rnd(), fx.plantA()).put("language", "espanol"), 400);
        register(fx.docAdmin(), docBody("DOC-" + rnd(), java.util.UUID.randomUUID().toString()), 400);

        register(fx.admin(), docBody("DOC-" + rnd(), null), 403);   // administrador de plataforma
        register(fx.techA(), docBody("DOC-" + rnd(), null), 403);   // técnico
        assertTrue(count("select count(*) from audit_events where event_type = 'DOCUMENT_REGISTERED'") >= 1);
    }

    @Test
    void cicloDeRevisionYVisibilidadPorPlanta() throws Exception {
        Fx fx = fixture();
        String id = register(fx.docAdmin(), docBody("DOC-" + rnd(), fx.plantA()), 201).get("id").asText();
        String url = DOCS + "/" + id;

        // un borrador no es visible para un técnico
        send(HttpMethod.GET, url, fx.techA(), null, 404);
        // el auditor sí lo ve (solo lectura)
        send(HttpMethod.GET, url, fx.auditor(), null, 200);

        send(HttpMethod.POST, url + "/approve", fx.docAdmin(), null, 409);   // no se puede aprobar un borrador
        assertEquals("EN_REVISION", send(HttpMethod.POST, url + "/submit", fx.docAdmin(), null, 200)
                .get("status").asText());
        send(HttpMethod.POST, url + "/submit", fx.docAdmin(), null, 409);
        send(HttpMethod.POST, url + "/approve", fx.admin(), null, 403);      // la plataforma no aprueba documentos

        JsonNode approved = send(HttpMethod.POST, url + "/approve", fx.docAdmin(), null, 200);
        assertEquals("VIGENTE", approved.get("status").asText());
        assertFalse(approved.get("effectiveDate").isNull());

        send(HttpMethod.GET, url, fx.techA(), null, 200);
        send(HttpMethod.GET, url, fx.techB(), null, 404);                    // otra planta
        JsonNode list = send(HttpMethod.GET, DOCS + "?status=VIGENTE", fx.techA(), null, 200);
        assertTrue(list.get("totalElements").asInt() >= 1);
        JsonNode listB = send(HttpMethod.GET, DOCS + "?plantId=" + fx.plantA(), fx.techB(), null, 200);
        assertEquals(0, listB.get("totalElements").asInt());

        send(HttpMethod.PUT, url, fx.docAdmin(), docBody("DOC-X", fx.plantA()).toString(), 409);
    }

    @Test
    void edicionDeBorradorDevolucionYVersiones() throws Exception {
        Fx fx = fixture();
        JsonNode created = register(fx.docAdmin(), docBody("DOC-" + rnd(), fx.plantA()), 201);
        String id = created.get("id").asText();
        String url = DOCS + "/" + id;

        ObjectNode edit = docBody(created.get("code").asText(), fx.plantA()).put("title", "Título corregido");
        assertEquals("Título corregido", send(HttpMethod.PUT, url, fx.docAdmin(), edit.toString(), 200)
                .get("title").asText());

        send(HttpMethod.POST, url + "/submit", fx.docAdmin(), null, 200);
        send(HttpMethod.POST, url + "/return", fx.docAdmin(), mapper.createObjectNode().put("reason", "corto").toString(), 400);
        assertEquals("BORRADOR", send(HttpMethod.POST, url + "/return", fx.docAdmin(),
                mapper.createObjectNode().put("reason", "Faltan datos del fabricante").toString(), 200)
                .get("status").asText());

        send(HttpMethod.POST, url + "/submit", fx.docAdmin(), null, 200);
        send(HttpMethod.POST, url + "/approve", fx.docAdmin(), null, 200);

        JsonNode withVersion = send(HttpMethod.POST, url + "/versions", fx.docAdmin(),
                mapper.createObjectNode().put("changeNote", "Actualización del procedimiento").toString(), 201);
        assertEquals(2, withVersion.get("currentVersion").asInt());
        assertEquals("BORRADOR", withVersion.get("status").asText());
        assertEquals(2, send(HttpMethod.GET, url + "/versions", fx.docAdmin(), null, 200).size());
    }

    @Test
    void obsolescenciaYDocumentosVencidos() throws Exception {
        Fx fx = fixture();
        JsonNode approved = approvedDoc(fx, fx.plantA());
        String url = DOCS + "/" + approved.get("id").asText();

        assertEquals("OBSOLETO", send(HttpMethod.POST, url + "/obsolete", fx.docAdmin(), null, 200)
                .get("status").asText());
        send(HttpMethod.GET, url, fx.techA(), null, 404);
        send(HttpMethod.POST, url + "/versions", fx.docAdmin(), null, 409);
        send(HttpMethod.POST, url + "/submit", fx.docAdmin(), null, 409);

        // un documento con vencimiento pasado no puede aprobarse
        String expiredId = register(fx.docAdmin(),
                docBody("DOC-" + rnd(), fx.plantA()).put("effectiveDate", "2020-01-01").put("expiryDate", "2020-12-31"),
                201).get("id").asText();
        send(HttpMethod.POST, DOCS + "/" + expiredId + "/submit", fx.docAdmin(), null, 200);
        send(HttpMethod.POST, DOCS + "/" + expiredId + "/approve", fx.docAdmin(), null, 409);
    }
}
