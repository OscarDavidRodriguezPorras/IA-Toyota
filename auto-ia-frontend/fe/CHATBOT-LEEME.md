# Chatbot de manuales (RAG) · AUTO-IA PRO

Copia estas carpetas/archivos dentro de `auto-ia-frontend/fe/` (respetando rutas):
- `src/ChatBot.jsx`
- `src/chatbot/` (vectorDB.js, llm.js, seed.js, chatbot.css)
- `public/manuales/` (index.json + 3 manuales DEMO)
- `scripts/ingestar-manuales.mjs`

## Único cambio en un archivo existente: `src/Workspace.jsx`
1. Con los otros imports:  `import { ChatBot } from './ChatBot.jsx'`
2. Justo antes de `{toastMsg && ...}`:  `<ChatBot user={user} />`

## Activar la IA (gratis)
1. Crea una API key en https://aistudio.google.com/apikey
2. Abre el chat (botón 💬) -> ⚙ Ajustes -> pega la key -> Guardar. (Queda solo en el navegador de cada usuario.)
3. Si el modelo por defecto (`gemini-flash-latest`) falla, usa "Listar modelos" y elige otro.
Sin key el chat funciona en modo documental: muestra los fragmentos de los manuales con su fuente.

## Cargar los 3 manuales reales
```
npm i -D pdf-parse@1.1.1
node scripts/ingestar-manuales.mjs "Hilux.pdf" --codigo=MAN-001 "Corolla.pdf" "Hiace.pdf"
```
Luego quita las 3 entradas "-demo" de `public/manuales/index.json` (y sus .json). Al abrir la app, cada
navegador vectoriza los manuales y los guarda en localStorage (se repite solo si subes `version`).
Los PDF escaneados (imágenes) necesitan OCR antes. Límite de localStorage: ~5 MB (≈ 2-3 MB de texto en total).
