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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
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
        "app.test.marker=admin-integration"
})
class AdminIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    private static final String ADMIN_PASS = "ClaveDePrueba-2026!";
    private static final String USER_PASS = "ClaveUsuario-2026!";
    private static final String TECNICO = "TECNICO_MANTENIMIENTO";

    @Autowired
    MockMvc mvc;
    @Autowired
    ObjectMapper mapper;
    @Autowired
    JdbcTemplate jdbc;

    // ---------- utilidades ----------

    private JsonNode send(HttpMethod method, String url, String token, String body, int expectedStatus)
            throws Exception {
        MockHttpServletRequestBuilder builder = request(method, url).accept(MediaType.APPLICATION_JSON);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        String content = mvc.perform(builder)
                .andExpect(status().is(expectedStatus))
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
        return loginToken("admin.test", ADMIN_PASS);
    }

    private JsonNode createPlant(String token, String code, int expected) throws Exception {
        ObjectNode body = mapper.createObjectNode()
                .put("code", code).put("name", "Planta de prueba").put("location", "Ubicación de prueba");
        return send(HttpMethod.POST, "/api/v1/plants", token, body.toString(), expected);
    }

    private JsonNode createPlant(String token) throws Exception {
        return createPlant(token, "P" + rnd(), 201);
    }

    private JsonNode createLine(String token, String plantId) throws Exception {
        ObjectNode body = mapper.createObjectNode()
                .put("plantId", plantId).put("code", "L" + rnd()).put("name", "Línea de prueba");
        return send(HttpMethod.POST, "/api/v1/production-lines", token, body.toString(), 201);
    }

    private JsonNode createAsset(String token, String lineId) throws Exception {
        ObjectNode body = mapper.createObjectNode()
                .put("lineId", lineId).put("code", "A" + rnd())
                .put("name", "Activo de prueba").put("equipmentFamily", "Familia de prueba");
        return send(HttpMethod.POST, "/api/v1/assets", token, body.toString(), 201);
    }

    private JsonNode createUser(String token, String role, List<String> plantIds, List<String> assetIds,
                                String password, int expected) throws Exception {
        String suffix = rnd().toLowerCase();
        ObjectNode body = mapper.createObjectNode()
                .put("username", "u" + suffix)
                .put("email", "u" + suffix + "@example.com")
                .put("fullName", "Usuario de prueba")
                .put("password", password);
        body.putArray("roles").add(role);
        ArrayNode plants = body.putArray("plantIds");
        plantIds.forEach(plants::add);
        ArrayNode assets = body.putArray("assetIds");
        assetIds.forEach(assets::add);
        return send(HttpMethod.POST, "/api/v1/users", token, body.toString(), expected);
    }

    private int countAudit(String eventType) {
        Integer n = jdbc.queryForObject("select count(*) from audit_events where event_type = ?",
                Integer.class, eventType);
        return n == null ? 0 : n;
    }

    // ---------- pruebas ----------

    @Test
    void flujoCompletoDeAdministracionYAislamientoDelTecnico() throws Exception {
        String admin = adminToken();
        JsonNode plant = createPlant(admin);
        String plantId = plant.get("id").asText();
        JsonNode line = createLine(admin, plantId);
        JsonNode asset = createAsset(admin, line.get("id").asText());
        assertEquals(plantId, asset.get("plantId").asText());

        JsonNode user = createUser(admin, TECNICO, List.of(plantId), List.of(), USER_PASS, 201);
        String tech = loginToken(user.get("username").asText(), USER_PASS);

        JsonNode plants = send(HttpMethod.GET, "/api/v1/plants", tech, null, 200);
        assertEquals(1, plants.get("totalElements").asInt());
        assertEquals(plantId, plants.get("content").get(0).get("id").asText());

        JsonNode assets = send(HttpMethod.GET, "/api/v1/assets", tech, null, 200);
        assertEquals(1, assets.get("totalElements").asInt());

        assertTrue(countAudit("PLANT_CREATED") >= 1);
        assertTrue(countAudit("USER_CREATED") >= 1);
        assertTrue(countAudit("ASSET_CREATED") >= 1);
    }

    @Test
    void tecnicoNoPuedeAdministrarYLaDenegacionQuedaAuditada() throws Exception {
        String admin = adminToken();
        String plantId = createPlant(admin).get("id").asText();
        JsonNode user = createUser(admin, TECNICO, List.of(plantId), List.of(), USER_PASS, 201);
        String tech = loginToken(user.get("username").asText(), USER_PASS);

        int before = countAudit("ACCESS_DENIED");
        createPlant(tech, "P" + rnd(), 403);
        send(HttpMethod.GET, "/api/v1/users", tech, null, 403);
        assertTrue(countAudit("ACCESS_DENIED") >= before + 2);
    }

    @Test
    void unTecnicoNoAccedeAPlantasAjenas() throws Exception {
        String admin = adminToken();
        String plantA = createPlant(admin).get("id").asText();
        String plantB = createPlant(admin).get("id").asText();
        JsonNode user = createUser(admin, TECNICO, List.of(plantA), List.of(), USER_PASS, 201);
        String tech = loginToken(user.get("username").asText(), USER_PASS);

        send(HttpMethod.GET, "/api/v1/plants/" + plantA, tech, null, 200);
        send(HttpMethod.GET, "/api/v1/plants/" + plantB, tech, null, 403);
        send(HttpMethod.GET, "/api/v1/production-lines?plantId=" + plantB, tech, null, 403);
        send(HttpMethod.GET, "/api/v1/assets?plantId=" + plantB, tech, null, 403);
    }

    @Test
    void laRestriccionPorActivoLimitaLoQueVeElUsuario() throws Exception {
        String admin = adminToken();
        String plantId = createPlant(admin).get("id").asText();
        String lineId = createLine(admin, plantId).get("id").asText();
        String asset1 = createAsset(admin, lineId).get("id").asText();
        String asset2 = createAsset(admin, lineId).get("id").asText();

        JsonNode user = createUser(admin, TECNICO, List.of(plantId), List.of(asset1), USER_PASS, 201);
        String tech = loginToken(user.get("username").asText(), USER_PASS);

        JsonNode assets = send(HttpMethod.GET, "/api/v1/assets", tech, null, 200);
        assertEquals(1, assets.get("totalElements").asInt());
        assertEquals(asset1, assets.get("content").get(0).get("id").asText());
        send(HttpMethod.GET, "/api/v1/assets/" + asset1, tech, null, 200);
        send(HttpMethod.GET, "/api/v1/assets/" + asset2, tech, null, 403);
    }

    @Test
    void noSePuedeAsignarUnActivoDeUnaPlantaNoAsignada() throws Exception {
        String admin = adminToken();
        String plantA = createPlant(admin).get("id").asText();
        String plantB = createPlant(admin).get("id").asText();
        String lineB = createLine(admin, plantB).get("id").asText();
        String assetB = createAsset(admin, lineB).get("id").asText();

        JsonNode error = createUser(admin, TECNICO, List.of(plantA), List.of(assetB), USER_PASS, 400);
        assertEquals("INVALID_REQUEST", error.get("code").asText());
    }

    @Test
    void codigoDuplicadoDevuelve409() throws Exception {
        String admin = adminToken();
        String code = "D" + rnd();
        createPlant(admin, code, 201);
        JsonNode error = createPlant(admin, code, 409);
        assertEquals("CONFLICT", error.get("code").asText());
    }

    @Test
    void noSeDesactivaUnaPlantaConLineasActivasPeroSiEnCascadaManual() throws Exception {
        String admin = adminToken();
        String plantId = createPlant(admin).get("id").asText();
        String lineId = createLine(admin, plantId).get("id").asText();
        String assetId = createAsset(admin, lineId).get("id").asText();

        send(HttpMethod.DELETE, "/api/v1/plants/" + plantId, admin, null, 409);
        send(HttpMethod.DELETE, "/api/v1/production-lines/" + lineId, admin, null, 409);
        send(HttpMethod.DELETE, "/api/v1/assets/" + assetId, admin, null, 204);
        send(HttpMethod.DELETE, "/api/v1/production-lines/" + lineId, admin, null, 204);
        send(HttpMethod.DELETE, "/api/v1/plants/" + plantId, admin, null, 204);

        JsonNode plant = send(HttpMethod.GET, "/api/v1/plants/" + plantId, admin, null, 200);
        assertFalse(plant.get("active").asBoolean());
    }

    @Test
    void elAdministradorNoPuedeDeshabilitarseASiMismo() throws Exception {
        String admin = adminToken();
        String id = send(HttpMethod.GET, "/api/v1/auth/me", admin, null, 200).get("id").asText();

        ObjectNode body = mapper.createObjectNode()
                .put("email", "admin.test@example.com").put("fullName", "Administrador inicial").put("enabled", false);
        send(HttpMethod.PUT, "/api/v1/users/" + id, admin, body.toString(), 409);
        send(HttpMethod.DELETE, "/api/v1/users/" + id, admin, null, 409);
    }

    @Test
    void validacionesDeUsuario() throws Exception {
        String admin = adminToken();
        // contraseña demasiado corta
        JsonNode corta = createUser(admin, TECNICO, List.of(), List.of(), "corta", 400);
        assertEquals("VALIDATION_ERROR", corta.get("code").asText());
        // rol inexistente
        JsonNode rol = createUser(admin, "ROL_INEXISTENTE", List.of(), List.of(), USER_PASS, 400);
        assertEquals("INVALID_REQUEST", rol.get("code").asText());
    }

    @Test
    void unUsuarioDeshabilitadoPierdeElAccesoDeInmediato() throws Exception {
        String admin = adminToken();
        JsonNode user = createUser(admin, TECNICO, List.of(), List.of(), USER_PASS, 201);
        String tech = loginToken(user.get("username").asText(), USER_PASS);
        send(HttpMethod.GET, "/api/v1/auth/me", tech, null, 200);

        send(HttpMethod.DELETE, "/api/v1/users/" + user.get("id").asText(), admin, null, 204);
        send(HttpMethod.GET, "/api/v1/auth/me", tech, null, 401);
    }

    @Test
    void listadoDeUsuariosPaginadoYFiltrado() throws Exception {
        String admin = adminToken();
        createUser(admin, TECNICO, List.of(), List.of(), USER_PASS, 201);
        createUser(admin, TECNICO, List.of(), List.of(), USER_PASS, 201);

        JsonNode page = send(HttpMethod.GET, "/api/v1/users?role=" + TECNICO + "&size=1&sortBy=username",
                admin, null, 200);
        assertEquals(1, page.get("content").size());
        assertTrue(page.get("totalElements").asInt() >= 2);
        send(HttpMethod.GET, "/api/v1/users?sortBy=passwordHash", admin, null, 400);
    }
}
