# AUTO-IA PRO · Frontend (React + Vite)

Frontend para el backend `toyota-diagnostico` (Spring Boot, `/api/v1`).

## Arranque
1. Levanta el backend (puerto 8080) y la base de datos (`docker-compose up` o desde IntelliJ).
2. En esta carpeta:
   ```
   npm install
   npm run dev
   ```
3. Abre http://localhost:5173 e inicia sesión con el usuario administrador que definiste en
   `BOOTSTRAP_ADMIN_*` o con cualquier usuario creado por el administrador de plataforma.

En desarrollo, Vite redirige `/api` a `http://localhost:8080`. Para producción define
`VITE_API_URL` (ver `.env.example`) y agrega el origen del frontend en `CORS_ALLOWED_ORIGINS`.

## Qué incluye
- Inicio (landing) y login con JWT (`/auth/login`, `/auth/me`, `/auth/logout`).
- Espacio de trabajo de 3 paneles:
  - Base de conocimiento: documentos agrupados por tipo, con filtro y estado de vigencia.
  - Asistente de diagnóstico: crear consulta (planta → línea → equipo, adjuntos, Idempotency-Key),
    ver estado, ruta del caso, dictámenes y reaperturas.
  - Visor técnico y métricas: equipo afectado, adjuntos descargables y tablero por estado.
- Acciones según rol: escalar y valorar (técnico); iniciar revisión, dictamen, resolver, cerrar y
  pedir reapertura (especialista); aprobar o rechazar reapertura (supervisor).

## Pendiente (el backend ya lo soporta)
Pantallas de administración (usuarios, plantas, líneas, activos), registro y aprobación de
documentos, auditoría y trazabilidad, y reasignación de casos.
