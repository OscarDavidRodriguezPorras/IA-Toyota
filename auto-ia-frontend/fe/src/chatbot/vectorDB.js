// Motor vectorial propio (100% JS, 0 dependencias) con persistencia en localStorage.
// Evolución del ejemplo message.txt: mismo principio (texto -> vector -> similitud coseno),
// pero con vectores de dimensión fija (hashing), TF-IDF, stemming ligero en español y bigramas,
// de modo que los vectores guardados NO cambian cuando se agregan manuales nuevos.

const DIM = 262144                     // dimensión fija (espacio disperso: solo se guardan los índices con valor)
const K_META = 'autoia_vdb_meta_v1'    // índice de documentos
const K_DOC = 'autoia_vdb_doc_v1:'     // un registro por documento (aísla la cuota de 5 MB)

const STOPWORDS = new Set(('el la los las un una unos unas de del al y o u e en a ante con por para sin sobre entre '
  + 'que es son era fue ser se su sus lo le les me mi tu te nos si no mas muy ya como cuando donde este esta estos '
  + 'estas ese esa eso esto hay ha han he pero porque tambien segun cada todo todos toda todas otro otra otros otras').split(' '))

// Pequeño diccionario de sinónimos del dominio (se aplica solo a la consulta)
const SINONIMOS = {
  carro: ['vehiculo', 'auto'], auto: ['vehiculo'], coche: ['vehiculo'],
  falla: ['averia', 'problema', 'defecto'], averia: ['falla'], problema: ['falla'],
  ruido: ['sonido', 'vibracion'], vibracion: ['ruido'], golpeteo: ['ruido'],
  caliente: ['temperatura', 'sobrecalentamiento'], calienta: ['temperatura', 'sobrecalentamiento'], calentando: ['sobrecalentamiento'], calentamiento: ['sobrecalentamiento'], sobrecalentamiento: ['temperatura', 'caliente'],
  aceite: ['lubricante'], lubricante: ['aceite'], bateria: ['acumulador'],
  revisar: ['inspeccion', 'inspeccionar'], inspeccionar: ['revisar', 'inspeccion'],
  bloqueo: ['loto', 'etiquetado'], loto: ['bloqueo', 'etiquetado'],
  peligro: ['riesgo', 'seguridad'], riesgo: ['seguridad', 'peligro'],
}

// ---------- 1. Tokenizador ----------
const sinTildes = (t) => t.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '')

// Stemming ligero: no toca códigos con dígitos (P0301, DTC-12) para conservarlos exactos
function raiz(p) {
  if (/\d/.test(p) || p.length <= 4) return p
  const reglas = [['aciones', 'a'], ['uciones', 'u'], ['amiento', 'a'], ['imiento', 'i'], ['mente', ''],
    ['ando', ''], ['iendo', ''], ['adora', ''], ['ador', ''], ['acion', 'a'], ['ucion', 'u'],
    ['ables', ''], ['able', ''], ['ibles', ''], ['ible', ''], ['ados', ''], ['adas', ''], ['ado', ''], ['ada', ''],
    ['idos', ''], ['idas', ''], ['ido', ''], ['ida', ''], ['ar', ''], ['er', ''], ['ir', ''], ['es', ''], ['s', ''],
    ['a', ''], ['o', ''], ['e', '']]
  for (const [suf, rep] of reglas) {
    if (p.endsWith(suf) && p.length - suf.length >= 3) return p.slice(0, -suf.length) + rep
  }
  return p
}

export function tokenizar(texto) {
  return sinTildes(texto || '')
    .replace(/[^a-z0-9\s]/g, ' ')
    .split(/\s+/)
    .filter((p) => p.length > 1 && !STOPWORDS.has(p))
    .map(raiz)
}

// ---------- 2. Embedding: texto -> vector disperso de dimensión fija ----------
function hash(str) { // FNV-1a
  let h = 0x811c9dc5
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 0x01000193) }
  return (h >>> 0) % DIM
}

// Devuelve { [indice]: frecuencia } (unigramas + bigramas)
export function generarEmbedding(texto) {
  const toks = tokenizar(texto)
  const v = {}
  toks.forEach((t, i) => {
    const a = hash(t); v[a] = (v[a] || 0) + 1
    if (i > 0) { const b = hash(toks[i - 1] + '_' + t); v[b] = (v[b] || 0) + 0.6 }
  })
  return v
}
const aFlat = (v) => Object.entries(v).flatMap(([k, n]) => [+k, Math.round(n * 100) / 100])
const deFlat = (arr) => { const v = {}; for (let i = 0; i < arr.length; i += 2) v[arr[i]] = arr[i + 1]; return v }

// ---------- 3. Similitud coseno (igual que <=> en pgvector) ----------
export function similitudCoseno(a, b) {
  let dot = 0, na = 0, nb = 0
  for (const k in a) { na += a[k] * a[k]; if (k in b) dot += a[k] * b[k] }
  for (const k in b) nb += b[k] * b[k]
  return na === 0 || nb === 0 ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb))
}

// ---------- 4. Partición en fragmentos ----------
// El texto puede traer marcas "[[PAGINA n]]" y títulos (# ..., líneas numeradas o en MAYÚSCULAS).
export function fragmentar(texto, { max = 800, solape = 120 } = {}) {
  const out = []
  let pagina = null, seccion = ''
  let buf = ''
  const volcar = () => {
    const t = buf.trim()
    if (t.length > 40) out.push({ section: seccion, page: pagina, text: t })
    buf = buf.length > solape ? buf.slice(-solape).replace(/^\S*\s/, '') : ''
    if (buf.trim().length < 20) buf = ''
  }
  for (const linea of String(texto).replace(/\r/g, '').split('\n')) {
    const m = linea.match(/^\[\[PAGINA\s+(\d+)\]\]/i)
    if (m) { pagina = +m[1]; continue }
    const esTitulo = /^#{1,4}\s+/.test(linea) || /^\d+(\.\d+)*[.)]?\s+[A-ZÁÉÍÓÚÑ][^.]{2,80}$/.test(linea.trim())
      || (/^[A-ZÁÉÍÓÚÑ0-9 \-:]{6,80}$/.test(linea.trim()) && /[A-ZÁÉÍÓÚÑ]{3}/.test(linea))
    if (esTitulo) { if (buf.trim()) volcar(); buf = ''; seccion = linea.replace(/^#+\s*/, '').trim() }
    if (!linea.trim()) { if (buf.length >= max * 0.6) volcar(); continue }
    buf += (buf ? '\n' : '') + linea
    if (buf.length >= max) volcar()
  }
  if (buf.trim()) volcar()
  return out
}

// ---------- 5. Base de datos vectorial en localStorage ----------
let cache = null // { meta, docs: Map(id -> doc), df: Map, N }

const leer = (k) => { try { return JSON.parse(localStorage.getItem(k)) } catch { return null } }
const meta = () => leer(K_META) || { docs: [] }

function cargar() {
  if (cache) return cache
  const m = meta()
  const docs = new Map()
  const validos = []
  for (const d of m.docs) {
    const reg = leer(K_DOC + d.id)
    if (!reg) continue
    reg.chunks.forEach((c) => { c.vec = deFlat(c.v) })
    docs.set(d.id, reg); validos.push(d)
  }
  const df = new Map(); let N = 0
  docs.forEach((d) => d.chunks.forEach((c) => {
    N++; Object.keys(c.vec).forEach((k) => df.set(k, (df.get(k) || 0) + 1))
  }))
  cache = { meta: { docs: validos }, docs, df, N }
  return cache
}
const invalidar = () => { cache = null }

export function listarDocumentos() { return cargar().meta.docs.slice() }
export function estadisticas() {
  const c = cargar()
  let bytes = 0
  c.meta.docs.forEach((d) => { bytes += (localStorage.getItem(K_DOC + d.id) || '').length * 2 })
  return { documentos: c.meta.docs.length, fragmentos: c.N, kb: Math.round(bytes / 1024) }
}

// doc: { id, title, code?, version?, source: 'seed'|'usuario', demo?, text }
export function indexarDocumento(doc) {
  const chunks = fragmentar(doc.text).map((f, i) => ({
    id: `${doc.id}#${i}`, section: f.section, page: f.page, text: f.text,
    v: aFlat(generarEmbedding(`${f.section} ${f.section} ${f.text}`)),
  }))
  if (!chunks.length) throw new Error('El documento no tiene texto utilizable.')
  const reg = { id: doc.id, title: doc.title, code: doc.code || '', version: doc.version || '1', source: doc.source || 'usuario', demo: !!doc.demo, chunks }
  try {
    localStorage.setItem(K_DOC + doc.id, JSON.stringify(reg))
  } catch (e) {
    throw new Error('localStorage está lleno (límite ~5 MB). Elimina un manual o usa un manual más corto.')
  }
  const m = meta()
  m.docs = m.docs.filter((d) => d.id !== doc.id)
  m.docs.push({ id: doc.id, title: reg.title, code: reg.code, version: reg.version, source: reg.source, demo: reg.demo, chunks: chunks.length })
  localStorage.setItem(K_META, JSON.stringify(m))
  invalidar()
  return chunks.length
}

export function eliminarDocumento(id) {
  localStorage.removeItem(K_DOC + id)
  const m = meta(); m.docs = m.docs.filter((d) => d.id !== id)
  localStorage.setItem(K_META, JSON.stringify(m))
  invalidar()
}

export function limpiarTodo() {
  meta().docs.forEach((d) => localStorage.removeItem(K_DOC + d.id))
  localStorage.removeItem(K_META)
  invalidar()
}

// Búsqueda semántica/léxica: coseno sobre vectores TF-IDF
export function buscar(consulta, { k = 5, minScore = 0.06 } = {}) {
  const { docs, df, N } = cargar()
  if (!N) return []
  const base = sinTildes(consulta).replace(/[^a-z0-9\s]/g, ' ').split(/\s+/)
  const extra = base.flatMap((p) => SINONIMOS[p] || [])
  const q = generarEmbedding(`${consulta} ${extra.join(' ')}`)
  const idf = (key) => Math.log(1 + N / (1 + (df.get(key) || 0)))
  const pesar = (v) => { const o = {}; for (const key in v) o[key] = (1 + Math.log(v[key] + 0.4)) * idf(key); return o }
  const qw = pesar(q)
  const qToks = [...new Set(tokenizar(consulta))]
  const res = []
  docs.forEach((d) => d.chunks.forEach((c) => {
    // Refuerzo por coincidencia con el título del manual y de la sección (búsqueda híbrida)
    const rot = new Set(tokenizar(`${d.title} ${c.section}`))
    const cobertura = qToks.length ? qToks.filter((t) => rot.has(t)).length / qToks.length : 0
    const coseno = similitudCoseno(qw, pesar(c.vec))
    const score = coseno > 0 ? coseno + 0.2 * cobertura : 0
    if (score >= minScore) res.push({ score, docId: d.id, docTitle: d.title, docCode: d.code, version: d.version, demo: d.demo, section: c.section, page: c.page, text: c.text })
  }))
  return res.sort((a, b) => b.score - a.score).slice(0, k)
}
