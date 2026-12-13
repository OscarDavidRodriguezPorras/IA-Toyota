# Arquitectura

## Capas del backend

```
presentation   Controladores REST, DTO de entrada y salida, manejo de errores (JSON uniforme)
application    Servicios de casos de uso, reglas de negocio, autorización por rol/planta/activo
domain         Entidades, enumeraciones y la máquina de estados
infrastructure Repositorios, seguridad (JWT), configuración, almacenamiento de archivos
```

Decisión documentada: las entidades JPA viven en `domain.model` con anotaciones de persistencia, en lugar de
duplicar un modelo de dominio y un modelo de persistencia. Los controladores nunca exponen entidades: usan DTO.

## Seguridad

- **Autenticación**: `POST /auth/login` valida credenciales con BCrypt (coste 12) y emite un JWT HS256 con
  expiración. El token contiene solo el usuario (`sub`) y su identificador (`jti`).
- **Autorización en el servidor**: en cada petición se reconstruye el usuario desde la base de datos (roles, plantas
  y activos). Deshabilitar un usuario o cambiarle el rol surte efecto de inmediato. Nada se toma del cliente.
- **Cierre de sesión real**: `POST /auth/logout` guarda el `jti` en `revoked_tokens`.
- **Alcance**: `AccessGuard` (rol, planta, activo) y `CaseAccess` (visibilidad de incidencias). Toda denegación
  responde 403 y queda auditada como `ACCESS_DENIED` en una transacción independiente.
- **Aislamiento**: un usuario solo opera dentro de sus plantas; si tiene activos asignados, solo sobre esos activos.
- **Adjuntos**: el tipo se determina por la firma de bytes (PDF, JPG o PNG), no por extensión ni `Content-Type`;
  el nombre en disco lo genera el servidor; la descarga pasa por la misma autorización que la incidencia.
- **Errores**: formato único `{timestamp, status, code, message, correlationId, details}` sin trazas internas.
- **Correlación**: cada petición recibe un `X-Correlation-Id` que viaja a los logs y a la auditoría.

## Auditoría

`audit_events` es append-only: triggers en PostgreSQL rechazan `UPDATE`, `DELETE` y `TRUNCATE`, y el repositorio de
la aplicación solo expone escritura de nuevos eventos y lectura. Cada evento guarda actor, rol, tipo, fecha UTC,
correlation_id y un hash SHA-256 del payload (nunca contraseñas, tokens ni secretos).

## Idempotencia (RF-02)

`POST /technical-queries` exige `Idempotency-Key`. La clave y el hash del contenido (incluidos los adjuntos) se
guardan en `idempotency_keys` con `INSERT ... ON CONFLICT DO NOTHING`:

- primera solicitud: crea la incidencia (201);
- misma clave y mismo contenido: devuelve la original (200, `Idempotent-Replay: true`);
- misma clave y otro contenido: 409;
- solicitudes simultáneas: PostgreSQL hace esperar a la segunda hasta que la primera confirme, por lo que nunca se
  crean duplicados.

El código `MTTO-AAAA-NNNNNN` sale de un contador anual incrementado atómicamente dentro de la misma transacción.

## Máquina de estados

Toda transición pasa por `CaseTransitionService`, que valida la tabla de transiciones, exige un motivo y registra
actor, fecha UTC y motivo. Las operaciones están ya implementadas con rol:

| Operación | Transición | Rol |
|---|---|---|
| Crear | (nuevo) a RECIBIDO | Técnico |
| Escalar | RECIBIDO a ESCALADO (también desde otros estados previos) | Técnico autor |
| Iniciar revisión | ESCALADO a EN_REVISION | Especialista |
| Resolver | EN_REVISION a RESUELTO (exige dictamen en la revisión vigente) | Especialista |
| Cerrar | RESUELTO a CERRADO (exige dictamen) | Especialista |
| Reabrir | RESUELTO/CERRADO a EN_REVISION (solicita especialista, aprueba supervisor) | Especialista + Supervisor |

`CLASIFICADO`, `EN_BUSQUEDA`, `RESPUESTA_LISTA`, `SIN_EVIDENCIA` e `IA_PENDIENTE` están definidos en la tabla, pero
no tienen todavía ninguna operación que los ejecute: pertenecen a las Fases 2 y 3. No se simulan.

## Preparación para las fases siguientes

- **IA / RAG**: los adaptadores (proveedor LLM, embeddings) se agregarán como interfaces en `application` e
  implementaciones en `infrastructure`, sin tocar los servicios de incidencias. La clasificación escribirá
  `category`, `subcategory` y `risk_level` (columnas ya existentes) y avanzará el estado por
  `CaseTransitionService`.
- **pgvector**: nuevas migraciones Flyway (`documents` y `document_versions` ya existen como base).
- **n8n**: solo podrá invocar endpoints de la API con un rol de servicio acotado; no tiene autoridad para cambiar
  estados ni permisos porque toda transición exige actor, rol y motivo en el servidor.
- **Aviso LOTO**: toda respuesta accionable futura deberá incluir el recordatorio de verificar LOTO y los
  procedimientos oficiales de la planta.
