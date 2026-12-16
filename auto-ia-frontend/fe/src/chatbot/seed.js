// Carga inicial: lee /manuales/index.json y vectoriza en localStorage los manuales nuevos o actualizados.
// Para agregar manuales reales: ver scripts/ingestar-manuales.mjs
import { indexarDocumento, listarDocumentos, eliminarDocumento } from './vectorDB.js'

let corriendo = null
export function sembrarManuales() {
  if (!corriendo) corriendo = (async () => {
    const base = import.meta.env.BASE_URL || '/'
    const idx = await (await fetch(`${base}manuales/index.json`, { cache: 'no-cache' })).json()
    const actuales = new Map(listarDocumentos().map((d) => [d.id, d]))
    const listados = new Set(idx.manuales.map((m) => m.id))
    // Quita manuales de sistema que ya no estén en el índice (los del usuario no se tocan)
    actuales.forEach((d, id) => { if (d.source === 'seed' && !listados.has(id)) eliminarDocumento(id) })
    for (const m of idx.manuales) {
      const ya = actuales.get(m.id)
      if (ya && ya.version === String(m.version)) continue
      const doc = await (await fetch(`${base}manuales/${m.archivo}`, { cache: 'no-cache' })).json()
      indexarDocumento({ ...doc, id: m.id, version: String(m.version), source: 'seed' })
    }
  })().finally(() => { corriendo = null })
  return corriendo
}
