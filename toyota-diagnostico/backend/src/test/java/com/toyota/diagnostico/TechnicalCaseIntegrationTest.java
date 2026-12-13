package com.toyota.diagnostico;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@TestPropertySource(properties = {
        "DB_PASSWORD=no-se-usa-con-testcontainers",
        "JWT_SECRET=0123456789abcdef0123456789abcdef0123456789abcdef",
        "BOOTSTRAP_ADMIN_USERNAME=admin.test",
        "BOOTSTRAP_ADMIN_PASSWORD=ClaveDePrueba-2026!",
        "BOOTSTRAP_ADMIN_EMAIL=admin.test@example.com",
        "app.test.marker=case-integration",
        "app.storage.path=target/test-uploads"
})
class TechnicalCaseIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    private static final String CASES = "/api/v1/technical-queries";
    private static final String USER_PASS = "ClaveUsuario-2026!";
    private static final String SYMPTOMS = "La máquina presenta vibración anormal al arrancar";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;
    @Autowired
    JdbcTemplate jdbc;

    private record Fx(String admin, String plantId, String lineId, String assetId, String tech) {
    }

    // ---------- utilidades ----------

    private JsonNode send(HttpMethod method, String url, String token, String body, int expected) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, url).accept(MediaType.APPLICATION_JSON);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        String content = mvc.perform(builder).andExpect(status().is(expected))
                .andReturn().getResponse().getContentAsString();
        return content.isBlank() ? null : mapper.readTree(content);
    }

    private String rnd() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private String loginToken(String username, String password) throws Exception {
        ObjectNode body = mapper.createObjectNode().put("username", username).put("password", password);
        return send(HttpMethod.POST, "/api/v1/auth/login", null, body.toString(), 200).get("accessToken").asText();
    }

    private String adminToken() throws Exception {
        return loginToken("admin.test", "ClaveDePrueba-2026!");
    }

    private String createId(String token, String url, ObjectNode body) throws Exception {
        return send(HttpMethod.POST, url, token, body.toString(), 201).get("id").asText();
    }

    private String createPlant(String admin) throws Exception {
        return createId(admin, "/api/v1/plants", mapper.createObjectNode()
                .put("code", "P" + rnd()).put("name", "Planta de prueba"));
    }

    private String createLine(String admin, String plantId) throws Exception {
        return createId(admin, "/api/v1/production-lines", mapper.createObjectNode()
                .put("plantId", plantId).put("code", "L" + rnd()).put("name", "Línea de prueba"));
    }

    private String createAsset(String admin, String lineId) throws Exception {
        return createId(admin, "/api/v1/assets", mapper.createObjectNode()
                .put("lineId", lineId).put("code", "A" + rnd())
                .put("name", "Activo de prueba").put("equipmentFamily", "Familia de prueba"));
    }

    /** Crea un usuario con un rol y plantas, y devuelve su token. */
    private String userToken(String admin, String role, List<String> plantIds) throws Exception {
        String suffix = rnd().toLowerCase();
        ObjectNode body = mapper.createObjectNode()
                .put("username", "u" + suffix).put("email", "u" + suffix + "@example.com")
                .put("fullName", "Usuario de prueba").put("password", USER_PASS);
        body.putArray("roles").add(role);
        ArrayNode plants = body.putArray("plantIds");
        plantIds.forEach(plants::add);
        body.putArray("assetIds");
        send(HttpMethod.POST, "/api/v1/users", admin, body.toString(), 201);
        return loginToken("u" + suffix, USER_PASS);
    }

    private Fx fixture() throws Exception {
        String admin = adminToken();
        String plantId = createPlant(admin);
        String lineId = createLine(admin, plantId);
        String assetId = createAsset(admin, lineId);
        String tech = userToken(admin, "TECNICO_MANTENIMIENTO", List.of(plantId));
        return new Fx(admin, plantId, lineId, assetId, tech);
    }

    private ObjectNode caseBody(Fx fx, String symptoms) {
        return mapper.createObjectNode()
                .put("plantId", fx.plantId()).put("lineId", fx.lineId()).put("assetId", fx.assetId())
                .put("symptoms", symptoms).put("operationalContext", "Contexto operacional de prueba");
    }

    private MvcResult postCase(String token, String key, ObjectNode body) throws Exception {
        return mvc.perform(request(HttpMethod.POST, CASES)
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andReturn();
    }

    private JsonNode createCase(String token, String key, ObjectNode body, int expected) throws Exception {
        MvcResult result = postCase(token, key, body);
        assertEquals(expected, result.getResponse().getStatus(), result.getResponse().getContentAsString());
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private MvcResult postMultipart(String token, String key, ObjectNode body, MockMultipartFile... files)
            throws Exception {
        MockMultipartHttpServletRequestBuilder builder = multipart(CASES);
        builder.file(new MockMultipartFile("data", "", MediaType.APPLICATION_JSON_VALUE,
                body.toString().getBytes(StandardCharsets.UTF_8)));
        for (MockMultipartFile file : files) {
            builder.file(file);
        }
        builder.header("Authorization", "Bearer " + token).header("Idempotency-Key", key);
        return mvc.perform(builder).andReturn();
    }

    private byte[] png(int size) {
        byte[] bytes = new byte[size];
        byte[] signature = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        System.arraycopy(signature, 0, bytes, 0, signature.length);
        return bytes;
    }

    private MockMultipartFile pngFile(String name, int size) {
        return new MockMultipartFile("files", name, "image/png", png(size));
    }

    private String newKey() {
        return UUID.randomUUID().toString();
    }

    private int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }

    // ---------- pruebas ----------

    @Test
    void crearIncidenciaGeneraCodigoEstadoInicialYAuditoria() throws Exception {
        Fx fx = fixture();
        JsonNode created = createCase(fx.tech(), newKey(), caseBody(fx, SYMPTOMS), 201);

        String code = created.get("publicCode").asText();
        assertTrue(code.matches("MTTO-\\d{4}-\\d{6}"), code);
        assertEquals("RECIBIDO", created.get("status").asText());
        assertEquals(1, created.get("history").size());
        assertEquals(1, count("select count(*) from technical_cases where public_code = ?", code));
        assertTrue(count("select count(*) from audit_events where event_type = 'CASE_CREATED'") >= 1);

        JsonNode detail = send(HttpMethod.GET, CASES + "/" + created.get("id").asText(), fx.tech(), null, 200);
        assertEquals(code, detail.get("publicCode").asText());
        assertTrue(count("select count(*) from audit_events where event_type = 'CASE_VIEWED'") >= 1);
    }

    @Test
    void mismaClaveYMismoContenidoDevuelveLaIncidenciaOriginal() throws Exception {
        Fx fx = fixture();
        String key = newKey();
        ObjectNode body = caseBody(fx, SYMPTOMS);

        MvcResult first = postCase(fx.tech(), key, body);
        assertEquals(201, first.getResponse().getStatus());
        MvcResult second = postCase(fx.tech(), key, body);
        assertEquals(200, second.getResponse().getStatus());
        assertEquals("true", second.getResponse().getHeader("Idempotent-Replay"));

        String firstId = mapper.readTree(first.getResponse().getContentAsString()).get("id").asText();
        String secondId = mapper.readTree(second.getResponse().getContentAsString()).get("id").asText();
        assertEquals(firstId, secondId);
        assertEquals(1, count("select count(*) from idempotency_keys k join technical_cases c on c.id = k.case_id "
                + "where k.key_value = ?", key));
    }

    @Test
    void mismaClaveConOtroContenidoDevuelve409() throws Exception {
        Fx fx = fixture();
        String key = newKey();
        createCase(fx.tech(), key, caseBody(fx, SYMPTOMS), 201);
        JsonNode error = createCase(fx.tech(), key, caseBody(fx, SYMPTOMS + " y además huele a quemado"), 409);
        assertEquals("CONFLICT", error.get("code").asText());
        assertEquals(1, count("select count(*) from idempotency_keys where key_value = ?", key));
    }

    @Test
    void solicitudesConcurrentesConLaMismaClaveCreanUnaSolaIncidencia() throws Exception {
        Fx fx = fixture();
        String key = newKey();
        ObjectNode body = caseBody(fx, SYMPTOMS);
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MvcResult>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(pool.submit(() -> {
                start.await();
                return postCase(fx.tech(), key, body);
            }));
        }
        start.countDown();

        int created = 0;
        int replays = 0;
        Set<String> ids = new HashSet<>();
        for (Future<MvcResult> future : futures) {
            MvcResult result = future.get(90, TimeUnit.SECONDS);
            int code = result.getResponse().getStatus();
            if (code == 201) {
                created++;
            } else if (code == 200) {
                replays++;
            } else {
                fail("Estado inesperado " + code + ": " + result.getResponse().getContentAsString());
            }
            ids.add(mapper.readTree(result.getResponse().getContentAsString()).get("id").asText());
        }
        pool.shutdown();

        assertEquals(1, created);
        assertEquals(threads - 1, replays);
        assertEquals(1, ids.size());
        assertEquals(1, count("select count(*) from idempotency_keys k join technical_cases c on c.id = k.case_id "
                + "where k.key_value = ?", key));
    }

    @Test
    void creacionesConcurrentesGeneranCodigosUnicos() throws Exception {
        Fx fx = fixture();
        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MvcResult>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            ObjectNode body = caseBody(fx, SYMPTOMS + " número " + i);
            String key = newKey();
            futures.add(pool.submit(() -> {
                start.await();
                return postCase(fx.tech(), key, body);
            }));
        }
        start.countDown();

        Set<String> codes = new HashSet<>();
        for (Future<MvcResult> future : futures) {
            MvcResult result = future.get(90, TimeUnit.SECONDS);
            assertEquals(201, result.getResponse().getStatus(), result.getResponse().getContentAsString());
            codes.add(mapper.readTree(result.getResponse().getContentAsString()).get("publicCode").asText());
        }
        pool.shutdown();
        assertEquals(threads, codes.size());
    }

    @Test
    void validacionesDeEntrada() throws Exception {
        Fx fx = fixture();

        JsonNode corto = createCase(fx.tech(), newKey(), caseBody(fx, "corto"), 400);
        assertEquals("VALIDATION_ERROR", corto.get("code").asText());

        // sin cabecera Idempotency-Key
        mvc.perform(request(HttpMethod.POST, CASES).header("Authorization", "Bearer " + fx.tech())
                        .contentType(MediaType.APPLICATION_JSON).content(caseBody(fx, SYMPTOMS).toString()))
                .andExpect(status().isBadRequest());

        // clave con formato inválido
        createCase(fx.tech(), "x", caseBody(fx, SYMPTOMS), 400);

        // línea que no corresponde al activo
        String otherLine = createLine(fx.admin(), fx.plantId());
        ObjectNode inconsistent = caseBody(fx, SYMPTOMS).put("lineId", otherLine);
        JsonNode error = createCase(fx.tech(), newKey(), inconsistent, 400);
        assertEquals("INVALID_REQUEST", error.get("code").asText());
    }

    @Test
    void unTecnicoNoPuedeCrearEnUnActivoDeOtraPlanta() throws Exception {
        Fx fx = fixture();
        String plantB = createPlant(fx.admin());
        String lineB = createLine(fx.admin(), plantB);
        String assetB = createAsset(fx.admin(), lineB);
        ObjectNode body = mapper.createObjectNode().put("plantId", plantB).put("lineId", lineB)
                .put("assetId", assetB).put("symptoms", SYMPTOMS);
        createCase(fx.tech(), newKey(), body, 403);
        assertTrue(count("select count(*) from audit_events where event_type = 'ACCESS_DENIED'") >= 1);
    }

    @Test
    void adjuntosValidosSeGuardanYSePuedenDescargar() throws Exception {
        Fx fx = fixture();
        byte[] original = png(2048);
        MockMultipartFile file = new MockMultipartFile("files", "foto-falla.png", "image/png", original);
        MvcResult result = postMultipart(fx.tech(), newKey(), caseBody(fx, SYMPTOMS), file);
        assertEquals(201, result.getResponse().getStatus(), result.getResponse().getContentAsString());

        JsonNode created = mapper.readTree(result.getResponse().getContentAsString());
        assertEquals(1, created.get("attachments").size());
        assertEquals("image/png", created.get("attachments").get(0).get("mimeType").asText());
        String caseId = created.get("id").asText();
        String attachmentId = created.get("attachments").get(0).get("id").asText();

        byte[] downloaded = mvc.perform(get(CASES + "/" + caseId + "/attachments/" + attachmentId)
                        .header("Authorization", "Bearer " + fx.tech()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andReturn().getResponse().getContentAsByteArray();
        assertArrayEquals(original, downloaded);

        // otro técnico de la misma planta no puede descargarlo
        String otherTech = userToken(fx.admin(), "TECNICO_MANTENIMIENTO", List.of(fx.plantId()));
        mvc.perform(get(CASES + "/" + caseId + "/attachments/" + attachmentId)
                        .header("Authorization", "Bearer " + otherTech))
                .andExpect(status().isForbidden());
    }

    @Test
    void adjuntosInvalidosSeRechazan() throws Exception {
        Fx fx = fixture();
        ObjectNode body = caseBody(fx, SYMPTOMS);

        MockMultipartFile fakePdf = new MockMultipartFile("files", "manual.pdf", "application/pdf",
                "esto no es un pdf".getBytes(StandardCharsets.UTF_8));
        assertEquals(400, postMultipart(fx.tech(), newKey(), body, fakePdf).getResponse().getStatus());

        MockMultipartFile executable = new MockMultipartFile("files", "foto.png", "image/png",
                new byte[]{'M', 'Z', (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00});
        assertEquals(400, postMultipart(fx.tech(), newKey(), body, executable).getResponse().getStatus());

        MockMultipartFile wrongExtension = new MockMultipartFile("files", "datos.pdf", "application/pdf", png(512));
        assertEquals(400, postMultipart(fx.tech(), newKey(), body, wrongExtension).getResponse().getStatus());

        assertEquals(400, postMultipart(fx.tech(), newKey(), body,
                pngFile("a.png", 100), pngFile("b.png", 100), pngFile("c.png", 100), pngFile("d.png", 100))
                .getResponse().getStatus());

        MockMultipartFile tooBig = pngFile("grande.png", 10 * 1024 * 1024 + 1);
        assertEquals(400, postMultipart(fx.tech(), newKey(), body, tooBig).getResponse().getStatus());

        assertEquals(0, count("select count(*) from technical_cases where reporter_id = "
                + "(select id from users where username = ?)", "no-existe"));
    }

    @Test
    void laVisibilidadDependeDelRolYDeLaPlanta() throws Exception {
        Fx fx = fixture();
        String otherTech = userToken(fx.admin(), "TECNICO_MANTENIMIENTO", List.of(fx.plantId()));
        String supervisor = userToken(fx.admin(), "SUPERVISOR_PLANTA", List.of(fx.plantId()));
        String specialist = userToken(fx.admin(), "ESPECIALISTA_TECNICO", List.of(fx.plantId()));

        String caseId = createCase(fx.tech(), newKey(), caseBody(fx, SYMPTOMS), 201).get("id").asText();
        String url = CASES + "/" + caseId;

        send(HttpMethod.GET, url, fx.tech(), null, 200);
        send(HttpMethod.GET, url, otherTech, null, 403);
        send(HttpMethod.GET, url, supervisor, null, 200);
        send(HttpMethod.GET, url, specialist, null, 403);   // todavía no está escalada
        send(HttpMethod.GET, url, fx.admin(), null, 403);   // el administrador no accede al contenido

        assertEquals(1, send(HttpMethod.GET, CASES, fx.tech(), null, 200).get("totalElements").asInt());
        assertEquals(0, send(HttpMethod.GET, CASES, otherTech, null, 200).get("totalElements").asInt());
        assertEquals(1, send(HttpMethod.GET, CASES, supervisor, null, 200).get("totalElements").asInt());
        assertEquals(0, send(HttpMethod.GET, CASES, specialist, null, 200).get("totalElements").asInt());

        ObjectNode reason = mapper.createObjectNode().put("reason", "Se requiere criterio de un especialista");
        send(HttpMethod.POST, url + "/escalate", fx.tech(), reason.toString(), 200);

        send(HttpMethod.GET, url, specialist, null, 200);   // ahora sí la ve
        assertEquals(1, send(HttpMethod.GET, CASES, specialist, null, 200).get("totalElements").asInt());
        send(HttpMethod.GET, CASES + "?status=ESCALADO", supervisor, null, 200);
        send(HttpMethod.GET, CASES + "?status=NO_EXISTE", supervisor, null, 400);
        send(HttpMethod.GET, CASES + "?sortBy=symptoms", supervisor, null, 400);
    }

    @Test
    void escalarCambiaElEstadoRegistraElHistorialYRechazaLaRepeticion() throws Exception {
        Fx fx = fixture();
        String otherTech = userToken(fx.admin(), "TECNICO_MANTENIMIENTO", List.of(fx.plantId()));
        String caseId = createCase(fx.tech(), newKey(), caseBody(fx, SYMPTOMS), 201).get("id").asText();
        String url = CASES + "/" + caseId + "/escalate";
        ObjectNode reason = mapper.createObjectNode().put("reason", "Se requiere criterio de un especialista");

        send(HttpMethod.POST, url, fx.tech(), mapper.createObjectNode().put("reason", "corto").toString(), 400);
        send(HttpMethod.POST, url, otherTech, reason.toString(), 403);

        JsonNode escalated = send(HttpMethod.POST, url, fx.tech(), reason.toString(), 200);
        assertEquals("ESCALADO", escalated.get("status").asText());
        assertEquals(2, escalated.get("history").size());
        assertEquals("RECIBIDO", escalated.get("history").get(1).get("fromStatus").asText());
        assertEquals("ESCALADO", escalated.get("history").get(1).get("toStatus").asText());

        JsonNode repeated = send(HttpMethod.POST, url, fx.tech(), reason.toString(), 409);
        assertEquals("CONFLICT", repeated.get("code").asText());
        assertTrue(count("select count(*) from audit_events where event_type = 'CASE_ESCALATED'") >= 1);
        assertEquals(2, count("select count(*) from case_state_history where case_id = ?::uuid", caseId));
    }

    @Test
    void feedbackTecnico() throws Exception {
        Fx fx = fixture();
        String supervisor = userToken(fx.admin(), "SUPERVISOR_PLANTA", List.of(fx.plantId()));
        String caseId = createCase(fx.tech(), newKey(), caseBody(fx, SYMPTOMS), 201).get("id").asText();
        String url = CASES + "/" + caseId + "/feedback";

        ObjectNode ok = mapper.createObjectNode().put("rating", 5).put("resolved", true)
                .put("proposedCorrection", "Revisar también el sensor de vibración");
        JsonNode saved = send(HttpMethod.POST, url, fx.tech(), ok.toString(), 201);
        assertEquals(5, saved.get("rating").asInt());

        send(HttpMethod.POST, url, fx.tech(),
                mapper.createObjectNode().put("rating", 6).put("resolved", true).toString(), 400);
        send(HttpMethod.POST, url, supervisor, ok.toString(), 403);
        assertEquals(1, count("select count(*) from feedback where case_id = ?::uuid", caseId));
    }
}
