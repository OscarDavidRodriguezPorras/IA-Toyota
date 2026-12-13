# Frontend (React + Vite)
Requiere Node 18+ y el backend encendido en http://localhost:8080.

    npm install
    npm run dev

Abre http://localhost:5173 e inicia sesión con el administrador inicial (BOOTSTRAP_ADMIN_* del .env del backend).
Primer uso: en Administración crea planta, línea, activo y un usuario técnico.

Para otra URL del backend, copia .env.example a .env y cambia VITE_API_URL.

## No disponible porque el backend aún no lo ofrece
- Asistente IA, visor 3D, telemetría y carga del PDF de un manual.

## Limitaciones
- El supervisor reasigna escribiendo el ID del especialista (solo el administrador puede listar usuarios).
- Los selectores cargan hasta 100 plantas, líneas y activos.
