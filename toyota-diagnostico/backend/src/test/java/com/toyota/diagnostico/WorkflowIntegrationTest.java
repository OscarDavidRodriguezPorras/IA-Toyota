package com.toyota.diagnostico;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
        "app.test.marker=workflow-integration",
        "app.storage.path=target/test-uploads"
})
class WorkflowIntegrationTest extends ApiTestSupport {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    private record Fx(String admin, String plantId, String lineId, String assetId, String tech,
                      String specialist, String specialist2, String supervisor) {
    }

    private Fx fixture() throws Exception {
        String admin = adminToken();
        String plantId = createPlant(admin);
        String lineId = createLine(admin, plantId);
        String assetId = createAsset(admin, lineId);
        return new Fx(admin, plantId, lineId, assetId,
                userToken(admin, "TECNICO_MANTENIMIENTO", List.of(plantId)),
                userToken(admin, "ESPECIALISTA_TECNICO", List.of(plantId)),
                userToken(admin, "ESPECIALISTA_TECNICO", List.of(plantId)),
                userToken(admin, "SUPERVISOR_PLANTA", List.of(plantId)));
    }

    private String escalatedCase(Fx fx) throws Exception {
        String id = createCaseId(fx.tech(), fx.plantId(), fx.lineId(), fx.assetId());
        escalate(fx.tech(), id);
        return id;
    }

    private ObjectNode reason(String text) {
        return mapper.createObjectNode().put("reason", text);
    }

    private ObjectNode opinion(String text) {
        return mapper.createObjectNode().put("content", text);
    }

    @Test
    void cicloCompletoRevisionDictamenResolucionCierreYReapertura() throws Exception {
        Fx fx = fixture();
        String id = escalatedCase(fx);
        String base = CASES + "/" + id;

        JsonNode started = send(HttpMethod.POST, base + "/review/start", fx.specialist(), null, 200);
        assertEquals("EN_REVISION", started.get("status").asText());
        JsonNode workflow = send(HttpMethod.GET, base + "/workflow", fx.specialist(), null, 200);
        assertEquals(meId(fx.specialist()), workflow.get("assignment").get("assigneeId").asText());

        // otro especialista no puede dictaminar un caso asignado a alguien más
        send(HttpMethod.POST, base + "/opinions", fx.specialist2(),
                opinion("Dictamen del especialista equivocado, no debería aceptarse").toString(), 409);
        // sin dictamen no se puede resolver
        JsonNode noOpinion = send(HttpMethod.POST, base + "/resolve", fx.specialist(),
                reason("Intento de resolver sin dictamen").toString(), 409);
        assertEquals("CONFLICT", noOpinion.get("code").asText());
        // dictamen demasiado corto
        send(HttpMethod.POST, base + "/opinions", fx.specialist(), opinion("corto").toString(), 400);
        // el técnico y el supervisor no dictaminan ni resuelven
        send(HttpMethod.POST, base + "/resolve", fx.tech(), reason("El técnico no puede resolver").toString(), 403);
        send(HttpMethod.POST, base + "/opinions", fx.supervisor(),
                opinion("El supervisor no emite dictámenes técnicos").toString(), 403);

        send(HttpMethod.POST, base + "/opinions", fx.specialist(),
                opinion("Se reemplazó el sensor de vibración y se verificó la lectura en operación").toString(), 201);
        JsonNode resolved = send(HttpMethod.POST, base + "/resolve", fx.specialist(),
                reason("Falla corregida y verificada").toString(), 200);
        assertEquals("RESUELTO", resolved.get("status").asText());

        JsonNode closed = send(HttpMethod.POST, base + "/close", fx.specialist(),
                reason("Cierre tras verificación final").toString(), 200);
        assertEquals("CERRADO", closed.get("status").asText());
        assertEquals(5, closed.get("history").size());
        send(HttpMethod.POST, base + "/close", fx.specialist(), reason("Segundo cierre no válido").toString(), 409);
        send(HttpMethod.POST, base + "/assignments", fx.supervisor(),
                mapper.createObjectNode().put("assigneeId", meId(fx.specialist2())).toString(), 409);

        // reapertura: la solicita un especialista y la aprueba un supervisor
        ObjectNode justification = mapper.createObjectNode()
                .put("justification", "La falla reapareció a las pocas horas de la reparación");
        send(HttpMethod.POST, base + "/reopen-requests", fx.tech(), justification.toString(), 403);
        JsonNode request = send(HttpMethod.POST, base + "/reopen-requests", fx.specialist(),
                justification.toString(), 201);
        assertEquals("PENDIENTE", request.get("status").asText());
        send(HttpMethod.POST, base + "/reopen-requests", fx.specialist(), justification.toString(), 409);
        send(HttpMethod.POST, base + "/reopen-requests/" + request.get("id").asText() + "/approve",
                fx.specialist(), null, 403);

        JsonNode approved = send(HttpMethod.POST,
                base + "/reopen-requests/" + request.get("id").asText() + "/approve", fx.supervisor(), null, 200);
        assertEquals("APROBADA", approved.get("status").asText());
        assertEquals("EN_REVISION", send(HttpMethod.GET, base, fx.specialist(), null, 200).get("status").asText());

        // el dictamen anterior no sirve para la nueva revisión
        send(HttpMethod.POST, base + "/resolve", fx.specialist(), reason("Intento sin nuevo dictamen").toString(), 409);
        send(HttpMethod.POST, base + "/opinions", fx.specialist(),
                opinion("Se corrigió además la causa raíz: holgura en el soporte del motor").toString(), 201);
        send(HttpMethod.POST, base + "/resolve", fx.specialist(), reason("Falla corregida de raíz").toString(), 200);
        send(HttpMethod.POST, base + "/close", fx.specialist(), reason("Cierre definitivo del caso").toString(), 200);

        // una solicitud rechazada deja el caso cerrado
        JsonNode second = send(HttpMethod.POST, base + "/reopen-requests", fx.specialist(),
                mapper.createObjectNode().put("justification", "Se solicita reabrir por una observación del turno").toString(), 201);
        String rejectUrl = base + "/reopen-requests/" + second.get("id").asText() + "/reject";
        send(HttpMethod.POST, rejectUrl, fx.supervisor(), mapper.createObjectNode().toString(), 400);
        JsonNode rejected = send(HttpMethod.POST, rejectUrl, fx.supervisor(),
                mapper.createObjectNode().put("note", "La observación no corresponde a este equipo").toString(), 200);
        assertEquals("RECHAZADA", rejected.get("status").asText());
        assertEquals("CERRADO", send(HttpMethod.GET, base, fx.specialist(), null, 200).get("status").asText());

        assertTrue(count("select count(*) from audit_events where event_type = 'CASE_CLOSED'") >= 1);
        assertTrue(count("select count(*) from audit_events where event_type = 'CASE_REOPENED'") >= 1);
        assertTrue(count("select count(*) from audit_events where event_type = 'OPINION_REGISTERED'") >= 2);
    }

    @Test
    void reasignacionDeResponsables() throws Exception {
        Fx fx = fixture();
        String id = escalatedCase(fx);
        String base = CASES + "/" + id;
        String specialist2Id = meId(fx.specialist2());

        ObjectNode assignTo2 = mapper.createObjectNode().put("assigneeId", specialist2Id);
        send(HttpMethod.POST, base + "/assignments", fx.tech(), assignTo2.toString(), 403);
        JsonNode assignment = send(HttpMethod.POST, base + "/assignments", fx.supervisor(), assignTo2.toString(), 201);
        assertTrue(assignment.get("active").asBoolean());
        send(HttpMethod.POST, base + "/assignments", fx.supervisor(), assignTo2.toString(), 409);

        // responsable inválido: un técnico no puede ser responsable de un caso escalado
        ObjectNode toTech = mapper.createObjectNode().put("assigneeId", meId(fx.tech()));
        send(HttpMethod.POST, base + "/assignments", fx.supervisor(), toTech.toString(), 400);
        ObjectNode unknown = mapper.createObjectNode().put("assigneeId", java.util.UUID.randomUUID().toString());
        send(HttpMethod.POST, base + "/assignments", fx.supervisor(), unknown.toString(), 400);

        // solo el responsable asignado inicia la revisión
        send(HttpMethod.POST, base + "/review/start", fx.specialist(), null, 409);
        send(HttpMethod.POST, base + "/review/start", fx.specialist2(), null, 200);

        // reasignar de nuevo deja una única asignación activa
        ObjectNode backTo1 = mapper.createObjectNode().put("assigneeId", meId(fx.specialist()));
        send(HttpMethod.POST, base + "/assignments", fx.supervisor(), backTo1.toString(), 201);
        assertEquals(1, count("select count(*) from case_assignments where case_id = ?::uuid and active", id));
        assertEquals(2, count("select count(*) from case_assignments where case_id = ?::uuid", id));
        assertTrue(count("select count(*) from audit_events where event_type = 'CASE_REASSIGNED'") >= 2);
    }

    @Test
    void unCasoNoEscaladoNoPuedeRevisarse() throws Exception {
        Fx fx = fixture();
        String id = createCaseId(fx.tech(), fx.plantId(), fx.lineId(), fx.assetId());
        send(HttpMethod.POST, CASES + "/" + id + "/review/start", fx.specialist(), null, 403);
        send(HttpMethod.POST, CASES + "/" + id + "/resolve", fx.specialist(),
                reason("No debería poder resolver un caso que no ve").toString(), 403);
    }

    @Test
    void losDictamenesSonInmutablesEnLaBaseDeDatos() throws Exception {
        Fx fx = fixture();
        String id = escalatedCase(fx);
        send(HttpMethod.POST, CASES + "/" + id + "/review/start", fx.specialist(), null, 200);
        send(HttpMethod.POST, CASES + "/" + id + "/opinions", fx.specialist(),
                opinion("Dictamen técnico que no debe poder alterarse después").toString(), 201);

        assertThrows(DataAccessException.class, () -> jdbc.update("UPDATE technical_opinions SET content = 'x'"));
        assertThrows(DataAccessException.class, () -> jdbc.update("DELETE FROM technical_opinions"));
    }
}
