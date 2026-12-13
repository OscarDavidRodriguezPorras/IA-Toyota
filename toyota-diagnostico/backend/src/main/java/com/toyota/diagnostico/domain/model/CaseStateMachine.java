package com.toyota.diagnostico.domain.model;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.toyota.diagnostico.domain.model.CaseStatus.CERRADO;
import static com.toyota.diagnostico.domain.model.CaseStatus.CLASIFICADO;
import static com.toyota.diagnostico.domain.model.CaseStatus.EN_BUSQUEDA;
import static com.toyota.diagnostico.domain.model.CaseStatus.EN_REVISION;
import static com.toyota.diagnostico.domain.model.CaseStatus.ESCALADO;
import static com.toyota.diagnostico.domain.model.CaseStatus.IA_PENDIENTE;
import static com.toyota.diagnostico.domain.model.CaseStatus.RECIBIDO;
import static com.toyota.diagnostico.domain.model.CaseStatus.RESPUESTA_LISTA;
import static com.toyota.diagnostico.domain.model.CaseStatus.RESUELTO;
import static com.toyota.diagnostico.domain.model.CaseStatus.SIN_EVIDENCIA;

/**
 * Tabla de transiciones permitidas. En la Fase 1 solo tienen una operación real disponible
 * RECIBIDO -> ESCALADO y la creación (estado inicial RECIBIDO). El resto queda definido para
 * las fases siguientes y se activará cuando exista la operación que las ejecute; ningún cliente
 * externo puede forzar un estado: toda transición pasa por el servicio de transiciones.
 */
public final class CaseStateMachine {

    private static final Map<CaseStatus, Set<CaseStatus>> ALLOWED = new EnumMap<>(CaseStatus.class);

    static {
        allow(RECIBIDO, CLASIFICADO, ESCALADO);
        allow(CLASIFICADO, EN_BUSQUEDA, ESCALADO);
        allow(EN_BUSQUEDA, RESPUESTA_LISTA, SIN_EVIDENCIA, IA_PENDIENTE, ESCALADO);
        allow(IA_PENDIENTE, EN_BUSQUEDA, ESCALADO);
        allow(RESPUESTA_LISTA, RESUELTO, ESCALADO);
        allow(SIN_EVIDENCIA, ESCALADO);
        allow(ESCALADO, EN_REVISION);
        allow(EN_REVISION, RESUELTO);
        allow(RESUELTO, CERRADO, EN_REVISION);
        allow(CERRADO, EN_REVISION);
    }

    private CaseStateMachine() {
    }

    private static void allow(CaseStatus from, CaseStatus... to) {
        ALLOWED.put(from, EnumSet.copyOf(Arrays.asList(to)));
    }

    public static boolean canTransition(CaseStatus from, CaseStatus to) {
        return ALLOWED.getOrDefault(from, Set.of()).contains(to);
    }

    public static Set<CaseStatus> next(CaseStatus from) {
        return Collections.unmodifiableSet(ALLOWED.getOrDefault(from, Set.of()));
    }
}
