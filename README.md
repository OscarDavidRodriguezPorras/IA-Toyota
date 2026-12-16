# AUTO-IA PRO · Sistema Inteligente de Diagnóstico y Asistencia Técnica Industrial

Plataforma de **asistencia documental y gestión de incidencias** para mantenimiento automotriz e industrial (Toyota).
Los técnicos reportan fallas, consultan la base de conocimiento y escalan casos a especialistas; un **asistente con IA**
responde preguntas usando únicamente los manuales cargados.

> El sistema es informativo. No controla maquinaria, no se conecta a redes OT/SCADA/PLC y **no sustituye los manuales
> oficiales ni los procedimientos de bloqueo y etiquetado (LOTO)** de la planta.

## Qué incluye

| Módulo | Descripción |
|---|---|
| **Backend** (`toyota-diagnostico/`) | API REST con Spring Boot 3.3 y Java 21, PostgreSQL 16, migraciones Flyway, autenticación JWT, seis roles con autorización en el servidor, incidencias con idempotencia y máquina de estados, metadatos documentales y auditoría append-only |
| **Frontend** (`auto-ia-frontend/fe/`) | React 18 + Vite: login, espacio de trabajo de 3 paneles (base de conocimiento, asistente de diagnóstico, visor y métricas) y administración |
| **Chatbot de manuales** (`fe/src/ChatBot.jsx`, `fe/src/chatbot/`) | Asistente RAG: base vectorial propia en JavaScript guardada en `localStorage` + API gratuita de Google Gemini |
| **Documentación** (`docs/`) | Instalación, arquitectura, modelo de datos, endpoints, matriz de permisos e informe de la Fase 1 |

## Estructura del repositorio

```
.
├── README.md
├── docs/                         # Documentación técnica del backend
├── toyota-diagnostico/           # Backend + base de datos
│   ├── backend/                  # Spring Boot (Maven)
│   ├── docker-compose.yml
│   └── .env.example
└── auto-ia-frontend/fe/          # Frontend React + Vite
    ├── src/
    │   ├── ChatBot.jsx           # Widget del asistente
    │   └── chatbot/              # vectorDB.js · llm.js · seed.js · chatbot.css
    ├── public/manuales/          # Manuales en JSON + index.json
    └── scripts/ingestar-manuales.mjs
```

## Requisitos

- JDK 21 y Maven 3.9+ (o IntelliJ IDEA)
- Docker Desktop (PostgreSQL y pruebas con Testcontainers)
- Node.js 18 o superior
- Para el chatbot: una API key gratuita de Google Gemini (<https://aistudio.google.com/apikey>)

## Puesta en marcha

### 1. Base de datos y backend

```bash
cd toyota-diagnostico
cp .env.example .env          # en Windows: copy .env.example .env
# Edita .env: POSTGRES_PASSWORD, JWT_SECRET (mín. 32 caracteres) y BOOTSTRAP_ADMIN_*
docker compose up -d db
```

Ejecuta `DiagnosticoApplication` desde el IDE con las variables de entorno de `docs/INSTALACION.md`
(o `docker compose up -d --build` para levantar también el backend en contenedor).

- Salud: <http://localhost:8080/api/v1/health>
- Swagger: <http://localhost:8080/swagger-ui.html>
- Flyway aplica las migraciones al arrancar. No modifiques `V1__esquema_base.sql`.

### 2. Frontend

```bash
cd auto-ia-frontend/fe
npm install
npm run dev
```

Abre <http://localhost:5173> e inicia sesión con el administrador definido en `BOOTSTRAP_ADMIN_*`.
En desarrollo Vite redirige `/api` al puerto 8080. En producción define `VITE_API_URL` y agrega el origen del
frontend a `CORS_ALLOWED_ORIGINS`.

## Roles

| Rol | Resumen |
|---|---|
| Técnico de Mantenimiento | Crea incidencias, escala casos y consulta documentos vigentes de su planta |
| Especialista Técnico | Revisa, emite dictámenes, resuelve y cierra incidencias escaladas |
| Supervisor de Planta | Aprueba o rechaza reaperturas, reasigna responsables y ve métricas |
| Administrador Documental | Registra, revisa, aprueba y versiona documentos |
| Administrador de Plataforma | Gestiona usuarios, plantas, líneas y activos (sin acceso a documentos) |
| Auditor de Seguridad | Consulta auditoría y trazabilidad en solo lectura |

Detalle completo en [docs/MATRIZ_DE_PERMISOS.md](docs/MATRIZ_DE_PERMISOS.md).

## Chatbot de manuales

Botón 💬 en el espacio de trabajo. Responde **solo con lo que dicen los manuales cargados** y cita la fuente
(manual, sección y página). Funciona 100 % en el navegador:

1. **Carga:** al abrir la app, `seed.js` lee `public/manuales/index.json` y vectoriza los manuales nuevos o actualizados.
2. **Base vectorial:** `vectorDB.js` divide el texto en fragmentos, genera vectores TF-IDF de dimensión fija
   (con stemming en español, bigramas y sinónimos del dominio) y los guarda en `localStorage`.
3. **Búsqueda:** similitud coseno + refuerzo por coincidencia con título y sección.
4. **Respuesta:** los fragmentos más relevantes se envían a Gemini, que redacta la respuesta citando `[n]`.
   Si no hay fragmentos relevantes, **no se llama a la IA** y se recomienda escalar a un especialista.
5. **Sin API key** el chat sigue funcionando en modo documental (muestra los fragmentos y sus fuentes).
6. **Fallos temporales:** ante errores 429/500/503/504 reintenta y usa un modelo de respaldo.

### Activar la IA

Chat → ⚙ Ajustes → pega tu API key de Gemini → Guardar. La key queda solo en el navegador de cada usuario.
Modelo por defecto: `gemini-flash-latest` (editable en Ajustes).

### Cargar los manuales reales

```bash
cd auto-ia-frontend/fe
npm i -D pdf-parse@1.1.1
node scripts/ingestar-manuales.mjs "Manual1.pdf" --codigo=MAN-001 "Manual2.pdf" "Manual3.pdf"
```

El script genera `public/manuales/<id>.json` y actualiza `index.json`; si un manual ya existe, sube su `version`
para que los navegadores lo vuelvan a vectorizar. Los manuales marcados **DEMO** (`*-demo.json`) son de ejemplo:
elimínalos de `index.json` cuando cargues los reales. También se pueden agregar archivos `.txt`, `.md` o `.json`
desde ⚙ Ajustes.

### Preguntas de ejemplo

- ¿Cómo hago un bloqueo y etiquetado (LOTO)?
- El equipo hace ruido anormal, ¿cómo lo diagnostico?
- ¿Qué hago si hay un derrame de aceite en el taller?
- El carro no arranca y solo hace un clic, ¿qué reviso?

### Limitaciones conocidas

- `localStorage` admite unos 5 MB (≈ 2-3 MB de texto entre todos los manuales). Para manuales muy extensos
  habría que migrar a IndexedDB.
- Los PDF escaneados (solo imágenes) necesitan OCR antes de ingestarlos.
- La API key vive en el navegador. Para producción conviene llamar a Gemini a través de un proxy en el backend.
- La capa gratuita de Gemini tiene cupos y puede saturarse (error 503); los reintentos lo mitigan pero no lo eliminan.
- El chat no se muestra a usuarios cuyo único rol es Administrador de Plataforma.

## Variables de entorno principales

| Variable | Descripción |
|---|---|
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `DB_PORT` | Base de datos (por defecto puerto 5433 en el equipo) |
| `JWT_SECRET` | Secreto de firma, mínimo 32 caracteres, distinto por entorno |
| `BOOTSTRAP_ADMIN_USERNAME/PASSWORD/EMAIL` | Primer administrador (solo si `users` está vacía; contraseña de 12+ caracteres) |
| `CORS_ALLOWED_ORIGINS` | Orígenes permitidos del frontend |
| `VITE_API_URL` | URL del backend para el frontend en producción |

La lista completa está en [docs/INSTALACION.md](docs/INSTALACION.md).

## Documentación

| Documento | Contenido |
|---|---|
| [docs/INSTALACION.md](docs/INSTALACION.md) | Requisitos, variables de entorno, ejecución y pruebas |
| [docs/ARQUITECTURA.md](docs/ARQUITECTURA.md) | Capas, seguridad, idempotencia y concurrencia |
| [docs/MODELO_DE_DATOS.md](docs/MODELO_DE_DATOS.md) | Tablas, restricciones y migraciones |
| [docs/ENDPOINTS.md](docs/ENDPOINTS.md) | Referencia de la API (también en Swagger UI) |
| [docs/MATRIZ_DE_PERMISOS.md](docs/MATRIZ_DE_PERMISOS.md) | Permisos por rol |
| [docs/INFORME_FASE1.md](docs/INFORME_FASE1.md) | Estado de cumplimiento, pruebas y limitaciones |

## Pendiente

Pantallas de administración restantes (registro y aprobación de documentos, auditoría y trazabilidad, reasignación
de casos) y servicio de frontend en `docker-compose.yml`.
