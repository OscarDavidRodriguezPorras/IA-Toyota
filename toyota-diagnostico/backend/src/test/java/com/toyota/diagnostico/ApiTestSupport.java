package com.toyota.diagnostico;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;

/** Utilidades comunes para las pruebas de integración de la API. */
abstract class ApiTestSupport {

    protected static final String USER_PASS = "ClaveUsuario-2026!";
    protected static final String CASES = "/api/v1/technical-queries";
    protected static final String SYMPTOMS = "La máquina presenta vibración anormal al arrancar";

    @Autowired
    protected MockMvc mvc;
    @Autowired
    protected ObjectMapper mapper;
    @Autowired
    protected JdbcTemplate jdbc;

    protected JsonNode send(HttpMethod method, String url, String token, String body, int expected) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, url).accept(MediaType.APPLICATION_JSON);
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        String content = mvc.perform(builder).andExpect(status().is(expected))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return content.isBlank() ? null : mapper.readTree(content);
    }

    protected String rnd() {
        return UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    protected String loginToken(String username, String password) throws Exception {
        ObjectNode body = mapper.createObjectNode().put("username", username).put("password", password);
        return send(HttpMethod.POST, "/api/v1/auth/login", null, body.toString(), 200).get("accessToken").asText();
    }

    protected String adminToken() throws Exception {
        return loginToken("admin.test", "ClaveDePrueba-2026!");
    }

    protected String meId(String token) throws Exception {
        return send(HttpMethod.GET, "/api/v1/auth/me", token, null, 200).get("id").asText();
    }

    protected String createId(String token, String url, ObjectNode body) throws Exception {
        return send(HttpMethod.POST, url, token, body.toString(), 201).get("id").asText();
    }

    protected String createPlant(String admin) throws Exception {
        return createId(admin, "/api/v1/plants", mapper.createObjectNode()
                .put("code", "P" + rnd()).put("name", "Planta de prueba"));
    }

    protected String createLine(String admin, String plantId) throws Exception {
        return createId(admin, "/api/v1/production-lines", mapper.createObjectNode()
                .put("plantId", plantId).put("code", "L" + rnd()).put("name", "Línea de prueba"));
    }

    protected String createAsset(String admin, String lineId) throws Exception {
        return createId(admin, "/api/v1/assets", mapper.createObjectNode()
                .put("lineId", lineId).put("code", "A" + rnd())
                .put("name", "Activo de prueba").put("equipmentFamily", "Familia de prueba"));
    }

    /** Crea un usuario con un rol y plantas, y devuelve su token de sesión. */
    protected String userToken(String admin, String role, List<String> plantIds) throws Exception {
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

    protected String createCaseId(String token, String plantId, String lineId, String assetId) throws Exception {
        ObjectNode body = mapper.createObjectNode()
                .put("plantId", plantId).put("lineId", lineId).put("assetId", assetId)
                .put("symptoms", SYMPTOMS).put("operationalContext", "Contexto operacional de prueba");
        String content = mvc.perform(request(HttpMethod.POST, CASES)
                        .header("Authorization", "Bearer " + token)
                        .header("Idempotency-Key", UUID.randomUUID().toString())
                        .contentType(MediaType.APPLICATION_JSON).content(body.toString()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return mapper.readTree(content).get("id").asText();
    }

    protected void escalate(String token, String caseId) throws Exception {
        ObjectNode reason = mapper.createObjectNode().put("reason", "Se requiere criterio de un especialista");
        send(HttpMethod.POST, CASES + "/" + caseId + "/escalate", token, reason.toString(), 200);
    }

    protected int count(String sql, Object... args) {
        Integer n = jdbc.queryForObject(sql, Integer.class, args);
        return n == null ? 0 : n;
    }
}
