# Modelo de datos

Migraciones Flyway: `V1__esquema_base.sql`, `V2__ajustes_fase1.sql`, `V3__flujo_de_revision_y_documentos.sql`.
`ddl-auto` está en `validate`: el esquema solo cambia por migraciones. No modificar migraciones ya aplicadas.
Identificadores internos: UUID. Fechas: `TIMESTAMPTZ` en UTC.

## Usuarios y permisos

| Tabla | Propósito |
|---|---|
| `roles` | Los seis roles (sembrados en V1) |
| `users` | Usuarios, hash BCrypt, estado habilitado |
| `user_roles` | Roles por usuario |
| `user_plants` | Plantas autorizadas por usuario |
| `user_assets` | Restricción opcional por activo (vacía = todos los activos de sus plantas) |
| `revoked_tokens` | `jti` de tokens cerrados (logout) |

## Estructura industrial

| Tabla | Restricciones destacadas |
|---|---|
| `plants` | Código único |
| `production_lines` | Pertenece a una planta; código único por planta |
| `assets` | Clave foránea compuesta `(line_id, plant_id)`: el activo solo puede estar en una línea de su planta |

## Incidencias

| Tabla | Propósito |
|---|---|
| `technical_cases` | Incidencia. Código público único con formato `MTTO-AAAA-NNNNNN` (CHECK). Síntomas de 15 a 4000 caracteres (CHECK). Clave compuesta `(asset_id, line_id, plant_id)` |
| `case_counters` | Contador anual para el código |
| `case_state_history` | Historial de transiciones: de, a, actor, motivo, fecha |
| `case_assignments` | Responsable del caso; índice único parcial: una sola asignación activa por caso |
| `attachments` | Metadatos (PDF/JPG/PNG, hasta 10 MB, SHA-256, ruta). Un trigger limita a 3 por caso |
| `feedback` | Utilidad 1 a 5, resolución confirmada, corrección propuesta |
| `idempotency_keys` | `(user_id, key_value)` único, hash del payload y caso asociado |
| `technical_opinions` | Dictámenes técnicos. **Inmutables** (trigger) |
| `reopen_requests` | Solicitudes de reapertura; índice único parcial: una pendiente por caso |

## Documentación (solo metadatos en la Fase 1)

| Tabla | Propósito |
|---|---|
| `documents` | Código único, tipo, fabricante, modelo compatible, familia, planta aplicable (opcional), idioma, versión actual, estado, vigencia, vencimiento, procedencia, responsable del registro |
| `document_versions` | Historial de versiones `(document_id, version)` único |

## Auditoría

| Tabla | Propósito |
|---|---|
| `audit_events` | Append-only (triggers que rechazan UPDATE, DELETE y TRUNCATE). Campos: actor, rol, tipo, fecha UTC, correlation_id, hash del payload, entidad afectada |
