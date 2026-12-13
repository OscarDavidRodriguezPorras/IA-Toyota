package com.toyota.diagnostico;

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
import java.util.function.Supplier;

/** Verifica la autorización de los seis roles contra los endpoints principales. */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = {
        "DB_PASSWORD=no-se-usa-con-testcontainers",
        "JWT_SECRET=0123456789abcdef0123456789abcdef0123456789abcdef",
        "BOOTSTRAP_ADMIN_USERNAME=admin.test",
        "BOOTSTRAP_ADMIN_PASSWORD=ClaveDePrueba-2026!",
        "BOOTSTRAP_ADMIN_EMAIL=admin.test@example.com",
        "app.test.marker=permission-matrix"
})
class PermissionMatrixIntegrationTest extends ApiTestSupport {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    private static final List<String> ROLES = List.of(
            "TECNICO_MANTENIMIENTO", "ESPECIALISTA_TECNICO", "SUPERVISOR_PLANTA",
            "ADMINISTRADOR_DOCUMENTAL", "ADMINISTRADOR_PLATAFORMA", "AUDITOR_SEGURIDAD");

    private record Probe(HttpMethod method, String url, Supplier<String> body, int[] expected) {
    }

    @Test
    void cadaRolSoloAccedeAlQueLeCorresponde() throws Exception {
        String admin = adminToken();
        String plantId = createPlant(admin);

        // orden de los tokens = orden de ROLES; el administrador de plataforma usa su propia sesión
        String[] tokens = new String[ROLES.size()];
        for (int i = 0; i < ROLES.size(); i++) {
            tokens[i] = "ADMINISTRADOR_PLATAFORMA".equals(ROLES.get(i))
                    ? admin
                    : userToken(admin, ROLES.get(i), List.of(plantId));
        }

        Supplier<String> newPlant = () -> mapper.createObjectNode()
                .put("code", "M" + rnd()).put("name", "Planta de la matriz").toString();
        Supplier<String> newDocument = () -> {
            ObjectNode body = mapper.createObjectNode()
                    .put("code", "MX-" + rnd()).put("title", "Documento de la matriz").put("docType", "SOP")
                    .put("language", "es").put("provenance", "Prueba de la matriz de permisos");
            return body.toString();
        };

        //                                                         TEC  ESP  SUP  DOC  PLA  AUD
        List<Probe> probes = List.of(
                new Probe(HttpMethod.GET, "/api/v1/auth/me", null, new int[]{200, 200, 200, 200, 200, 200}),
                new Probe(HttpMethod.GET, "/api/v1/plants", null, new int[]{200, 200, 200, 200, 200, 200}),
                new Probe(HttpMethod.GET, "/api/v1/production-lines", null, new int[]{200, 200, 200, 200, 200, 200}),
                new Probe(HttpMethod.GET, "/api/v1/assets", null, new int[]{200, 200, 200, 200, 200, 200}),
                new Probe(HttpMethod.POST, "/api/v1/plants", newPlant, new int[]{403, 403, 403, 403, 201, 403}),
                new Probe(HttpMethod.GET, "/api/v1/users", null, new int[]{403, 403, 403, 403, 200, 403}),
                new Probe(HttpMethod.GET, CASES, null, new int[]{200, 200, 200, 403, 403, 403}),
                new Probe(HttpMethod.GET, "/api/v1/metrics/dashboard", null, new int[]{200, 200, 200, 403, 403, 403}),
                new Probe(HttpMethod.GET, "/api/v1/documents", null, new int[]{200, 200, 200, 200, 403, 200}),
                new Probe(HttpMethod.POST, "/api/v1/documents", newDocument, new int[]{403, 403, 403, 201, 403, 403}),
                new Probe(HttpMethod.GET, "/api/v1/audit-events", null, new int[]{403, 403, 403, 403, 403, 200}));

        for (Probe probe : probes) {
            for (int i = 0; i < ROLES.size(); i++) {
                send(probe.method(), probe.url(), tokens[i], probe.body() == null ? null : probe.body().get(),
                        probe.expected()[i]);
            }
        }

        // sin autenticación, todo está protegido salvo el login y la salud
        send(HttpMethod.GET, "/api/v1/plants", null, null, 401);
        send(HttpMethod.GET, CASES, null, null, 401);
        send(HttpMethod.GET, "/api/v1/health", null, null, 200);
    }
}
