package com.toyota.diagnostico;

import com.toyota.diagnostico.domain.model.CaseStateMachine;
import com.toyota.diagnostico.domain.model.CaseStatus;
import org.junit.jupiter.api.Test;

import static com.toyota.diagnostico.domain.model.CaseStatus.CERRADO;
import static com.toyota.diagnostico.domain.model.CaseStatus.CLASIFICADO;
import static com.toyota.diagnostico.domain.model.CaseStatus.EN_REVISION;
import static com.toyota.diagnostico.domain.model.CaseStatus.ESCALADO;
import static com.toyota.diagnostico.domain.model.CaseStatus.RECIBIDO;
import static com.toyota.diagnostico.domain.model.CaseStatus.RESUELTO;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CaseStateMachineTest {

    @Test
    void permiteLasTransicionesDefinidas() {
        assertTrue(CaseStateMachine.canTransition(RECIBIDO, ESCALADO));
        assertTrue(CaseStateMachine.canTransition(RECIBIDO, CLASIFICADO));
        assertTrue(CaseStateMachine.canTransition(ESCALADO, EN_REVISION));
        assertTrue(CaseStateMachine.canTransition(EN_REVISION, RESUELTO));
        assertTrue(CaseStateMachine.canTransition(RESUELTO, CERRADO));
        assertTrue(CaseStateMachine.canTransition(RESUELTO, EN_REVISION));
        assertTrue(CaseStateMachine.canTransition(CERRADO, EN_REVISION));
    }

    @Test
    void rechazaTransicionesNoPermitidas() {
        assertFalse(CaseStateMachine.canTransition(RECIBIDO, CERRADO));
        assertFalse(CaseStateMachine.canTransition(RECIBIDO, RESUELTO));
        assertFalse(CaseStateMachine.canTransition(ESCALADO, CERRADO));
        assertFalse(CaseStateMachine.canTransition(EN_REVISION, CERRADO));
        assertFalse(CaseStateMachine.canTransition(CERRADO, RECIBIDO));
        assertFalse(CaseStateMachine.canTransition(CERRADO, RESUELTO));
    }

    @Test
    void ningunEstadoPuedePasarASiMismo() {
        for (CaseStatus status : CaseStatus.values()) {
            assertFalse(CaseStateMachine.canTransition(status, status), "No debe permitir " + status + " a " + status);
        }
    }

    @Test
    void todoEstadoSalvoElInicialEsAlcanzableDesdeAlgunOtro() {
        for (CaseStatus target : CaseStatus.values()) {
            if (target == RECIBIDO) {
                continue;
            }
            boolean reachable = false;
            for (CaseStatus from : CaseStatus.values()) {
                reachable |= CaseStateMachine.canTransition(from, target);
            }
            assertTrue(reachable, "Estado inalcanzable: " + target);
        }
    }
}
