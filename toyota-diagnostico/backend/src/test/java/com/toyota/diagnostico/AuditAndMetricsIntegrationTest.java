package com.toyota.diagnostico;

import com.fasterxml.jackson.databind.JsonNode;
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
        "app.test.marker=audit-metrics-integration",
        "app.storage.path=target/test-uploads"
})
class AuditAndMetricsIntegrationTest extends ApiTestSupport {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    private static final String AUDIT = "/api/v1/audit-events";

    private record Fx(String admin, String plantId, String lineId, String assetId, String tech,
                      String supervisor, String auditor) {
    }

    private Fx fixture() throws Exception {
        String admin = adminToken();
        String plantId = createPlant(admin);
        String lineId = createLine(admin, plantId);
        String assetId = createAsset(admin, lineId);
        return new Fx(admin, plantId, lineId, assetId,
                userToken(admin, "TECNICO_MANTENIMIENTO", List.of(plantId)),
                userToken(admin, "SUPERVISOR_PLANTA", List.of(plantId)),
                userToken(admin, "AUDITOR_SEGURIDAD", List.of()));
    }

    @Test
    void soloElAuditorConsultaLaAuditoriaYEsSoloLectura() throws Exception {
        Fx fx = fixture();
        send(HttpMethod.GET, AUDIT, fx.tech(), null, 403);
        send(HttpMethod.GET, AUDIT, fx.supervisor(), null, 403);
        send(HttpMethod.GET, AUDIT, fx.admin(), null, 403);

        JsonNode page = send(HttpMethod.GET, AUDIT + "?eventType=LOGIN_SUCCESS&size=5", fx.auditor(), null, 200);
        assertTrue(page.get("content").size() > 0);
        page.get("content").forEach(e -> assertEquals("LOGIN_SUCCESS", e.get("eventType").asText()));

        // el auditor no puede modificar ni borrar: no existen esas operaciones
        send(HttpMethod.PUT, AUDIT, fx.auditor(), "{}", 405);
        send(HttpMethod.DELETE, AUDIT, fx.auditor(), null, 405);
        send(HttpMethod.POST, AUDIT, fx.auditor(), "{}", 405);

        send(HttpMethod.GET, AUDIT + "?sortBy=payloadHash", fx.auditor(), null, 400);
    }

    @Test
    void cadaConsultaDeAuditoriaQuedaRegistrada() throws Exception {
        Fx fx = fixture();
        int before = count("select count(*) from audit_events where event_type = 'AUDIT_QUERIED'");
        send(HttpMethod.GET, AUDIT, fx.auditor(), null, 200);
        assertTrue(count("select count(*) from audit_events where event_type = 'AUDIT_QUERIED'") > before);
    }

    @Test
    void trazabilidadDeUnaIncidencia() throws Exception {
        Fx fx = fixture();
        String caseId = createCaseId(fx.tech(), fx.plantId(), fx.lineId(), fx.assetId());
        escalate(fx.tech(), caseId);

        JsonNode byEntity = send(HttpMethod.GET, AUDIT + "?entityType=CASE&entityId=" + caseId,
                fx.auditor(), null, 200);
        assertTrue(byEntity.get("totalElements").asInt() >= 2);

        JsonNode trace = send(HttpMethod.GET, "/api/v1/traceability/cases/" + caseId, fx.auditor(), null, 200);
        assertEquals("ESCALADO", trace.get("status").asText());
        assertEquals(2, trace.get("history").size());
        assertTrue(trace.get("auditEvents").size() >= 2);
        assertFalse(trace.toString().contains("symptoms"));

        send(HttpMethod.GET, "/api/v1/traceability/cases/" + caseId, fx.tech(), null, 403);
        send(HttpMethod.GET, "/api/v1/traceability/cases/" + java.util.UUID.randomUUID(), fx.auditor(), null, 404);
    }

    @Test
    void elTableroMuestraDatosRealesSegunElRol() throws Exception {
        Fx fx = fixture();
        JsonNode empty = send(HttpMethod.GET, "/api/v1/metrics/dashboard", fx.tech(), null, 200);
        assertEquals(0, empty.get("total").asInt());
        assertEquals(0, empty.get("recent").size());

        createCaseId(fx.tech(), fx.plantId(), fx.lineId(), fx.assetId());
        String second = createCaseId(fx.tech(), fx.plantId(), fx.lineId(), fx.assetId());
        escalate(fx.tech(), second);

        JsonNode dashboard = send(HttpMethod.GET, "/api/v1/metrics/dashboard", fx.tech(), null, 200);
        assertEquals(2, dashboard.get("total").asInt());
        assertEquals(1, dashboard.get("byStatus").get("RECIBIDO").asInt());
        assertEquals(1, dashboard.get("byStatus").get("ESCALADO").asInt());
        assertEquals(0, dashboard.get("byStatus").get("RESUELTO").asInt());
        assertEquals(2, dashboard.get("recent").size());

        assertEquals(2, send(HttpMethod.GET, "/api/v1/metrics/dashboard", fx.supervisor(), null, 200)
                .get("total").asInt());
        send(HttpMethod.GET, "/api/v1/metrics/dashboard", fx.admin(), null, 403);
        send(HttpMethod.GET, "/api/v1/metrics/dashboard", fx.auditor(), null, 403);
    }
}
