# Sistema Inteligente de Diagnóstico y Asistencia Técnica Industrial

Backend de la **Fase 1 (núcleo operativo)**: API REST con Spring Boot 3.3 y Java 21, PostgreSQL 16, migraciones con
Flyway, autenticación JWT, seis roles con autorización en el servidor, gestión de incidencias con idempotencia,
máquina de estados, metadatos documentales y auditoría append-only.

El sistema es **informativo y de asistencia documental**. No controla maquinaria, no se conecta a redes OT/SCADA/PLC
y no sustituye los manuales oficiales ni los procedimientos LOTO de la planta.

## Documentación

| Documento | Contenido |
|---|---|
| [docs/INSTALACION.md](docs/INSTALACION.md) | Requisitos, variables de entorno, cómo ejecutar y probar |
| [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md) | Capas, seguridad, idempotencia, concurrencia, preparación para fases siguientes |
| [docs/MODELO_DE_DATOS.md](docs/MODELO_DE_DATOS.md) | Tablas, restricciones y migraciones |
| [docs/ENDPOINTS.md](docs/ENDPOINTS.md) | Referencia de la API (también en Swagger UI) |
| [docs/MATRIZ_DE_PERMISOS.md](docs/MATRIZ_DE_PERMISOS.md) | Qué puede hacer cada rol |
| [docs/INFORME_FASE1.md](docs/INFORME_FASE1.md) | Estado real de cumplimiento, pruebas y limitaciones |

## Inicio rápido

```
copy .env.example .env        # y completar los valores
docker compose up -d db
```

Luego ejecutar `DiagnosticoApplication` desde el IDE con las variables de entorno de `docs/INSTALACION.md`,
y abrir `http://localhost:8080/swagger-ui.html`.
