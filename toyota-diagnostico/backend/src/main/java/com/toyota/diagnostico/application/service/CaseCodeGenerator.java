package com.toyota.diagnostico.application.service;

import com.toyota.diagnostico.application.exception.ConflictException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Year;
import java.time.ZoneOffset;

/**
 * Genera MTTO-AAAA-NNNNNN con un contador anual incrementado de forma atómica en la base de datos.
 * Debe invocarse dentro de la transacción que crea la incidencia: el bloqueo de la fila del contador
 * serializa las creaciones concurrentes, y si la transacción falla el número no se consume.
 */
@Component
public class CaseCodeGenerator {

    private static final long MAX_SEQUENCE = 999_999L;

    private final JdbcTemplate jdbc;

    public CaseCodeGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public String next() {
        int year = Year.now(ZoneOffset.UTC).getValue();
        Long value = jdbc.queryForObject(
                "INSERT INTO case_counters (year, last_value) VALUES (?, 1) "
                        + "ON CONFLICT (year) DO UPDATE SET last_value = case_counters.last_value + 1 "
                        + "RETURNING last_value", Long.class, year);
        if (value == null || value > MAX_SEQUENCE) {
            throw new ConflictException("Se agotó la numeración de incidencias del año");
        }
        return String.format("MTTO-%04d-%06d", year, value);
    }
}
