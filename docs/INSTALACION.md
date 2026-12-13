# Instalación y ejecución

## Requisitos

- JDK 21
- Docker Desktop (para PostgreSQL y para las pruebas con Testcontainers)
- IntelliJ IDEA (trae su propio Maven) o Maven 3.9+

## Variables de entorno

| Variable | Obligatoria | Descripción |
|---|---|---|
| `DB_PASSWORD` | Sí | Contraseña de PostgreSQL (igual a `POSTGRES_PASSWORD` del `.env`) |
| `DB_URL` | No | Por defecto `jdbc:postgresql://localhost:5433/diagnostico` |
| `DB_USER` | No | Por defecto `diagnostico` |
| `JWT_SECRET` | Sí | Mínimo 32 caracteres. Distinto por entorno |
| `JWT_TTL_MINUTES` | No | Duración del token (por defecto 60) |
| `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_PASSWORD`, `BOOTSTRAP_ADMIN_EMAIL` | Solo la primera vez | Crean el primer Administrador de Plataforma si la tabla `users` está vacía (contraseña de 12 caracteres o más) |
| `CORS_ALLOWED_ORIGINS` | No | Orígenes permitidos, separados por comas (por defecto `http://localhost:5173`) |
| `APP_STORAGE_PATH` | No | Carpeta de adjuntos (por defecto `./uploads`) |

Generar un `JWT_SECRET` (PowerShell):

```
-join ((1..48) | ForEach-Object { '{0:x}' -f (Get-Random -Maximum 16) })
```

## Ejecución local

1. Copiar `.env.example` a `.env` y completar los valores.
2. `docker compose up -d db` (PostgreSQL queda publicado en el puerto **5433** del equipo).
3. Ejecutar `DiagnosticoApplication` con las variables de entorno anteriores.
4. Flyway aplica las migraciones al arrancar. Con `ddl-auto: validate`, Hibernate comprueba que las entidades
   coinciden con el esquema.
5. Probar: `http://localhost:8080/api/v1/health` y `http://localhost:8080/swagger-ui.html`.

## Ejecución con Docker Compose

`docker compose up -d --build` levanta PostgreSQL y el backend. Debe existir un `.env` con `JWT_SECRET` y las
variables `BOOTSTRAP_ADMIN_*`. Los adjuntos se guardan en el volumen `uploads` (ver `docker-compose.yml`).

## Pruebas

Las pruebas de integración usan PostgreSQL real mediante Testcontainers, por lo que **Docker debe estar abierto**.

```
mvn test          # o ejecutar las clases de src/test desde el IDE
```

## Problemas frecuentes

- **`password authentication failed`**: el puerto 5432 puede estar ocupado por otro PostgreSQL del equipo; este
  proyecto usa el 5433. Si se cambió la contraseña después de crear el volumen: `docker compose down -v`.
- **Testcontainers: `Could not find a valid Docker environment`**: versión antigua de Testcontainers con un Docker
  reciente. El `pom.xml` fija `testcontainers.version` a 1.21.4.
- **`Could not find or load main class`**: el IDE tiene abierta otra carpeta del proyecto; abrir la carpeta real.
