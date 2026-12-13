package com.toyota.diagnostico.application.service;

/** replay = true cuando la clave de idempotencia ya existía y se devuelve la incidencia original. */
public record CreateOutcome(CaseDetail detail, boolean replay) {
}
