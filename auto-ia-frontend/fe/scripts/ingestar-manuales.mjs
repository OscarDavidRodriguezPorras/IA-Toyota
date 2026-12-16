// Convierte manuales reales (PDF, TXT, MD) a public/manuales/*.json y actualiza index.json.
// Uso (desde la carpeta fe/):
//   npm i -D pdf-parse@1.1.1
//   node scripts/ingestar-manuales.mjs "C:/manuales/Hilux.pdf" "C:/manuales/Corolla.pdf" "C:/manuales/Hiace.pdf"
// Opcional: --codigo=MAN-001 --titulo="Manual Hilux"  (se aplica al archivo inmediatamente anterior)
// Al abrir la app, el navegador vectoriza los manuales nuevos y los guarda en localStorage.
import fs from 'node:fs'
import path from 'node:path'

const OUT = path.resolve('public/manuales')
const IDX = path.join(OUT, 'index.json')
fs.mkdirSync(OUT, { recursive: true })
const idx = fs.existsSync(IDX) ? JSON.parse(fs.readFileSync(IDX, 'utf8')) : { manuales: [] }

const args = process.argv.slice(2)
const archivos = []
for (const a of args) {
  if (a.startsWith('--codigo=')) archivos.at(-1).codigo = a.slice(9)
  else if (a.startsWith('--titulo=')) archivos.at(-1).titulo = a.slice(9)
  else archivos.push({ ruta: a })
}
if (!archivos.length) { console.error('Indica al menos un archivo .pdf, .txt o .md'); process.exit(1) }

async function textoPdf(ruta) {
  const { default: pdf } = await import('pdf-parse/lib/pdf-parse.js')
  const paginas = []
  await pdf(fs.readFileSync(ruta), {
    pagerender: async (p) => {
      const c = await p.getTextContent()
      let y, t = ''
      for (const it of c.items) { t += (y === it.transform[5] || y === undefined ? '' : '\n') + it.str; y = it.transform[5] }
      paginas.push(t); return t
    },
  })
  return paginas.map((t, i) => `[[PAGINA ${i + 1}]]\n${t}`).join('\n')
}

for (const f of archivos) {
  const ext = path.extname(f.ruta).toLowerCase()
  const base = path.basename(f.ruta, ext)
  const id = base.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, '')
  const text = ext === '.pdf' ? await textoPdf(f.ruta) : fs.readFileSync(f.ruta, 'utf8')
  if (text.replace(/\s/g, '').length < 200) { console.error(`✗ ${f.ruta}: casi sin texto (¿PDF escaneado? necesita OCR).`); continue }
  fs.writeFileSync(path.join(OUT, `${id}.json`), JSON.stringify({ title: f.titulo || base, code: f.codigo || '', text }))
  const prev = idx.manuales.find((m) => m.id === id)
  const version = prev ? prev.version + 1 : 1 // subir la versión fuerza a los navegadores a re-vectorizar
  idx.manuales = idx.manuales.filter((m) => m.id !== id).concat({ id, archivo: `${id}.json`, version })
  console.log(`✓ ${base} -> ${id}.json (${Math.round(text.length / 1024)} KB de texto, v${version})`)
}
fs.writeFileSync(IDX, JSON.stringify(idx, null, 1))
console.log('Listo. Para quitar los manuales DEMO, borra sus entradas de public/manuales/index.json.')
