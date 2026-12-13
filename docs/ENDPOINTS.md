# API REST (v1)

Documentación interactiva: `http://localhost:8080/swagger-ui.html` (OpenAPI en `/v3/api-docs`).
Todas las rutas, salvo login y salud, requieren `Authorization: Bearer <token>`.
Los listados aceptan `page`, `size` (máximo 100), `sortBy` (lista blanca por recurso) y `direction`.
Error uniforme: `{timestamp, status, code, message, correlationId, details}`.

## Autenticación y salud
- `POST /api/v1/auth/login` · `GET /api/v1/auth/me` · `POST /api/v1/auth/logout`
- `GET /api/v1/health` (público, estado real de la base de datos)

## Estructura industrial (lectura: todos, con su alcance; escritura: Administrador de Plataforma)
- `GET|POST /api/v1/plants` · `GET|PUT|DELETE /api/v1/plants/{id}`
- `GET|POST /api/v1/production-lines` · `GET|PUT|DELETE /api/v1/production-lines/{id}`
- `GET|POST /api/v1/assets` · `GET|PUT|DELETE /api/v1/assets/{id}`
- `DELETE` hace baja lógica. No se desactiva una planta con líneas activas ni una línea con activos activos (409).

## Usuarios (Administrador de Plataforma)
- `GET|POST /api/v1/users` · `GET|PUT|DELETE /api/v1/users/{id}`
- `PUT /api/v1/users/{id}/roles` · `/plants` · `/assets` · `/password`

## Incidencias
- `POST /api/v1/technical-queries` (JSON, o multipart con partes `data` y `files`; cabecera `Idempotency-Key` obligatoria)
- `GET /api/v1/technical-queries` (filtros: `q`, `status`, `plantId`, `category`, `riskLevel`)
- `GET /api/v1/technical-queries/{id}`
- `POST /api/v1/technical-queries/{id}/escalate` · `POST .../feedback`
- `GET /api/v1/technical-queries/{id}/attachments/{attachmentId}`

## Flujo de revisión técnica
- `POST .../{id}/review/start` · `POST .../{id}/opinions` · `POST .../{id}/resolve` · `POST .../{id}/close`
- `POST .../{id}/reopen-requests` · `POST .../{id}/reopen-requests/{requestId}/approve` · `.../reject`
- `POST .../{id}/assignments` · `GET .../{id}/workflow`

## Documentos (metadatos)
- `GET|POST /api/v1/documents` · `GET|PUT /api/v1/documents/{id}`
- `POST .../{id}/submit` · `/approve` · `/return` · `/obsolete`
- `POST|GET .../{id}/versions`

## Auditoría, trazabilidad y métricas
- `GET /api/v1/audit-events` (Auditor): filtros `eventType`, `actorId`, `entityType`, `entityId`, `correlationId`, `from`, `to`
- `GET /api/v1/traceability/cases/{caseId}` (Auditor)
- `GET /api/v1/metrics/dashboard` (Técnico, Especialista, Supervisor): totales por estado y actividad reciente

## Códigos de respuesta habituales
`200`, `201`, `204`, `400` validación, `401` sin sesión o token inválido, `403` sin permiso, `404`, `409` conflicto
(clave de idempotencia con otro contenido, transición no permitida, duplicados), `413` archivo demasiado grande.
