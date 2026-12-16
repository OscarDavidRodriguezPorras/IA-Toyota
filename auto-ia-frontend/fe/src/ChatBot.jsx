import { useEffect, useRef, useState } from 'react'
import './chatbot/chatbot.css'
import { responder, cargarConfig, guardarConfig, listarModelos, MODELO_POR_DEFECTO } from './chatbot/llm.js'
import { sembrarManuales } from './chatbot/seed.js'
import { estadisticas, indexarDocumento, listarDocumentos, eliminarDocumento } from './chatbot/vectorDB.js'

const SUGERENCIAS = ['¿Cómo hago un bloqueo y etiquetado (LOTO)?', '¿Qué reviso en la inspección diaria?', 'El equipo hace ruido anormal, ¿cómo lo diagnostico?']

// Render seguro (sin HTML): **negrita**, listas y saltos de línea
function Texto({ t }) {
  return t.split('\n').map((l, i) => (
    <p key={i} className={/^\s*(\d+[.)]|[-•*])\s/.test(l) ? 'cb-li' : ''}>
      {l.split(/(\*\*[^*]+\*\*)/g).map((s, j) => (s.startsWith('**') && s.endsWith('**') ? <b key={j}>{s.slice(2, -2)}</b> : s))}
    </p>
  ))
}

function Fuentes({ fuentes }) {
  if (!fuentes?.length) return null
  return (
    <details className="cb-src">
      <summary>Fuentes consultadas ({fuentes.length})</summary>
      {fuentes.map((f, i) => (
        <div key={i} className="cb-frag">
          <b>[{i + 1}] {f.docTitle}{f.demo ? ' · DEMO' : ''}</b>
          <small>{[f.docCode, f.section && `§ ${f.section}`, f.page && `pág. ${f.page}`, `similitud ${(f.score * 100).toFixed(0)}%`].filter(Boolean).join(' · ')}</small>
          <p>{f.text.length > 380 ? f.text.slice(0, 380) + '…' : f.text}</p>
        </div>
      ))}
    </details>
  )
}

function Ajustes({ onClose, onChange }) {
  const [cfg, setCfg] = useState(cargarConfig())
  const [modelos, setModelos] = useState([])
  const [msg, setMsg] = useState('')
  const [docs, setDocs] = useState(listarDocumentos())
  const refrescar = () => { setDocs(listarDocumentos()); onChange() }

  const guardar = () => { guardarConfig({ ...cfg, apiKey: cfg.apiKey.trim(), model: cfg.model.trim() || MODELO_POR_DEFECTO }); setMsg('Guardado.') }
  const modelosFn = async () => {
    try { setMsg('Consultando…'); const m = await listarModelos(cfg.apiKey.trim()); setModelos(m); setMsg(`${m.length} modelos disponibles.`) }
    catch (e) { setMsg(e.message) }
  }
  const subir = async (e) => {
    const f = e.target.files?.[0]; e.target.value = ''
    if (!f) return
    try {
      let doc
      const txt = await f.text()
      if (f.name.endsWith('.json')) { doc = JSON.parse(txt); doc.id = doc.id || `u-${Date.now()}` }
      else doc = { id: `u-${Date.now()}`, title: f.name.replace(/\.[^.]+$/, ''), text: txt }
      const n = indexarDocumento({ ...doc, source: 'usuario' })
      setMsg(`"${doc.title}" vectorizado: ${n} fragmentos.`); refrescar()
    } catch (x) { setMsg(x.message) }
  }
  const st = estadisticas()

  return (
    <div className="cb-set">
      <label>API key de Google Gemini (gratis, en aistudio.google.com/apikey)
        <input type="password" value={cfg.apiKey} onChange={(e) => setCfg({ ...cfg, apiKey: e.target.value })} placeholder="AIza…" autoComplete="off" />
      </label>
      <label>Modelo
        <input list="cb-models" value={cfg.model} onChange={(e) => setCfg({ ...cfg, model: e.target.value })} />
        <datalist id="cb-models">{modelos.map((m) => <option key={m} value={m} />)}</datalist>
      </label>
      <div className="row"><button className="btn sm primary" onClick={guardar}>Guardar</button>
        <button className="btn sm" onClick={modelosFn} disabled={!cfg.apiKey.trim()}>Listar modelos</button></div>
      <hr />
      <b>Manuales en la base vectorial</b>
      <small className="muted">{st.documentos} manuales · {st.fragmentos} fragmentos · {st.kb} KB en localStorage</small>
      {docs.map((d) => (
        <div key={d.id} className="cb-doc"><span>{d.title}{d.demo ? ' · DEMO' : ''}<small> {d.chunks} frag.</small></span>
          <button className="btn sm ghost" onClick={() => { eliminarDocumento(d.id); refrescar() }}>Quitar</button></div>
      ))}
      <label className="btn sm cb-up">Agregar manual (.txt, .md, .json)<input type="file" accept=".txt,.md,.json" onChange={subir} hidden /></label>
      {msg && <small className="warn-text" role="status">{msg}</small>}
      <button className="btn sm ghost" onClick={onClose}>Volver al chat</button>
    </div>
  )
}

export function ChatBot({ user }) {
  const soloAdminPlataforma = user?.roles?.length && user.roles.every((r) => r === 'ADMINISTRADOR_PLATAFORMA')
  const [abierto, setAbierto] = useState(false)
  const [ajustes, setAjustes] = useState(false)
  const [listo, setListo] = useState(false)
  const [error, setError] = useState('')
  const [msgs, setMsgs] = useState([{ role: 'bot', text: 'Hola, soy el asistente técnico. Respondo con base en los manuales cargados y te indico la fuente. Describe la falla, el componente o el código.' }])
  const [txt, setTxt] = useState('')
  const [busy, setBusy] = useState(false)
  const fin = useRef(null)

  useEffect(() => { sembrarManuales().then(() => setListo(true)).catch((e) => { setError('No se pudieron cargar los manuales: ' + e.message); setListo(true) }) }, [])
  useEffect(() => { fin.current?.scrollIntoView({ block: 'end' }) }, [msgs, busy, abierto])

  if (soloAdminPlataforma) return null

  const enviar = async (q) => {
    const pregunta = (q ?? txt).trim()
    if (!pregunta || busy) return
    setTxt(''); setBusy(true)
    const hist = msgs.filter((m) => m.text).map((m) => ({ role: m.role === 'bot' ? 'model' : 'user', text: m.text }))
    setMsgs((m) => [...m, { role: 'user', text: pregunta }])
    const r = await responder(pregunta, hist)
    setMsgs((m) => [...m, { role: 'bot', text: r.texto, fuentes: r.fuentes, modo: r.modo }])
    setBusy(false)
  }

  return (
    <>
      <button className="cb-fab" onClick={() => setAbierto(!abierto)} aria-label={abierto ? 'Cerrar asistente' : 'Abrir asistente de manuales'}>{abierto ? '✕' : '💬'}</button>
      {abierto && (
        <section className="cb-win" role="dialog" aria-label="Asistente de manuales">
          <header><b>Asistente de manuales</b><button className="btn sm ghost" onClick={() => setAjustes(!ajustes)} aria-label="Ajustes">⚙ Ajustes</button></header>
          {ajustes ? <Ajustes onClose={() => setAjustes(false)} onChange={() => setMsgs((m) => [...m])} /> : (
            <>
              <div className="cb-log">
                {msgs.map((m, i) => (
                  <div key={i} className={`cb-msg ${m.role}`}>
                    <Texto t={m.text} />
                    {m.role === 'bot' && <Fuentes fuentes={m.fuentes} />}
                  </div>
                ))}
                {msgs.length === 1 && <div className="chips">{SUGERENCIAS.map((s) => <button key={s} className="chip" onClick={() => enviar(s)}>{s}</button>)}</div>}
                {busy && <div className="cb-msg bot muted">Consultando manuales…</div>}
                {error && <div className="alert err">{error}</div>}
                <div ref={fin} />
              </div>
              <div className="cb-note">Apoyo informativo: no sustituye el manual oficial ni los procedimientos LOTO de la planta.</div>
              <form className="cb-in" onSubmit={(e) => { e.preventDefault(); enviar() }}>
                <input value={txt} onChange={(e) => setTxt(e.target.value)} placeholder={listo ? 'Escribe tu consulta técnica…' : 'Cargando manuales…'} disabled={!listo} aria-label="Consulta" />
                <button className="btn primary" disabled={busy || !listo || !txt.trim()}>Enviar</button>
              </form>
            </>
          )}
        </section>
      )}
    </>
  )
}
