# Informe de cumplimiento de la Fase 1 (backend)

Este informe distingue lo que **se verificó ejecutándolo** de lo que **está implementado pero aún no se ejecutó**.

## Criterio de verificación

- **Verificado**: la funcionalidad está cubierta por pruebas de integración contra PostgreSQL real (Testcontainers)
  que se ejecutaron en el equipo del desarrollador con resultado exitoso (Partes 1, 2 y 3), o se ejecutó la
  aplicación y se comprobó a mano (inicio de sesión).
- **Implementado, pendiente de verificar**: el código y sus pruebas están entregados, pero todavía no se ejecutaron
  (Parte 4). Hasta correr `mvn test` no debe darse por cumplido.
- **Pendiente / fuera de alcance**: no está implementado en esta entrega.

## Criterios de aceptación

| # | Criterio | Estado |
|---|---|---|
| 1 | Frontend y backend conectados | Pendiente: el frontend está a cargo de otro integrante. La API y el CORS están listos |
| 2 | PostgreSQL almacena datos reales | Verificado |
| 3 | Flyway gestiona las migraciones | V1 y V2 verificadas. V3: implementada, pendiente de verificar |
| 4 | JWT funciona | Verificado |
| 5 | Los seis roles están implementados | Verificado los roles de las Partes 1 a 3. Dictamen, reapertura, documentos y auditoría: pendiente de verificar (Parte 4) |
| 6 | Permisos validados en el servidor | Verificado (Partes 1 a 3). La matriz completa de los seis roles: pendiente de verificar |
| 7 | Aislamiento por planta y activo | Verificado |
| 8 | Administrar plantas, líneas y activos | Verificado |
| 9 | Registrar y consultar incidencias | Verificado |
| 10 | Idempotencia (incluida la concurrencia y el 409) | Verificado |
| 11 | Máquina de estados con transiciones controladas | Creación y escalamiento: verificado. Revisión, dictamen, resolución, cierre y reapertura: pendiente de verificar |
| 12 | Auditoría de las operaciones relevantes | Verificado en las Partes 1 a 3. Consulta de auditoría y trazabilidad: pendiente de verificar |
| 13 | Docker Compose permite iniciar el entorno | `db` verificado. El servicio `backend` en contenedor no se ha probado |
| 14 | Swagger documenta la API | Implementado (springdoc); revisar en `/swagger-ui.html` |
| 15 | Las pruebas principales pasan | Partes 1 a 3: sí. Parte 4: pendiente |

## Pruebas incluidas

Autenticación, administración, incidencias, flujo de revisión, documentos, auditoría y métricas, matriz de permisos de
los seis roles, máquina de estados y validación de adjuntos. Las pruebas de integración usan PostgreSQL real.
Los servicios se prueban a través de la API; no hay pruebas unitarias con dobles (mocks) de cada servicio.

## Limitaciones conocidas

- No hay bloqueo por intentos fallidos de inicio de sesión (cada intento queda auditado).
- Al restablecer una contraseña, los tokens ya emitidos siguen siendo válidos hasta que expiren.
- `revoked_tokens` no se purga automáticamente.
- TLS no se configura en la aplicación: debe terminarse en un proxy inverso en producción.
- Swagger UI está habilitado sin autenticación; en producción conviene restringirlo.
- El estado documental es por documento, no por versión; una nueva versión devuelve el documento a BORRADOR.
- No se ha medido rendimiento (p95) ni se hicieron pruebas de carga.
- Un archivo de más de 10 MB lo rechaza el servidor con 413; en las pruebas con MockMvc se rechaza con 400.

## Preparado para las siguientes fases

- Estados `CLASIFICADO`, `EN_BUSQUEDA`, `RESPUESTA_LISTA`, `SIN_EVIDENCIA` e `IA_PENDIENTE` definidos en la máquina
  de estados; columnas `category`, `subcategory` y `risk_level` en `technical_cases`.
- Tablas `documents` y `document_versions` listas para la ingesta (Fase 2).
- Arquitectura por capas con puntos de extensión para adaptadores de IA, sin tocar el núcleo.

## Fuera del alcance de la Fase 1 (no implementado, a propósito)

Integración con proveedores LLM, clasificación por IA, embeddings, pgvector, búsqueda semántica, RAG, verificación de
grounding, prompts dinámicos, ingesta automática de PDF, workflows n8n, notificaciones y fine-tuning.
