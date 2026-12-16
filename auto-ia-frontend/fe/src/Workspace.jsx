import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, qs } from './api.js'
import { Brand } from './App.jsx'
import { Engine } from './Engine.jsx'
import { Admin } from './Admin.jsx'
import { ChatBot } from './ChatBot.jsx'

const R = { TEC: 'TECNICO_MANTENIMIENTO', ESP: 'ESPECIALISTA_TECNICO', SUP: 'SUPERVISOR_PLANTA', DOC: 'ADMINISTRADOR_DOCUMENTAL' }
const ROLE_LABEL = { TECNICO_MANTENIMIENTO: 'Técnico de mantenimiento', ESPECIALISTA_TECNICO: 'Especialista técnico', SUPERVISOR_PLANTA: 'Supervisor de planta', ADMINISTRADOR_DOCUMENTAL: 'Admin. documental', ADMINISTRADOR_PLATAFORMA: 'Admin. de plataforma', AUDITOR_SEGURIDAD: 'Auditor de seguridad' }
const STATUS = { RECIBIDO: 'Recibido', CLASIFICADO: 'Clasificado', EN_BUSQUEDA: 'En búsqueda', RESPUESTA_LISTA: 'Respuesta lista', SIN_EVIDENCIA: 'Sin evidencia', ESCALADO: 'Escalado', EN_REVISION: 'En revisión', IA_PENDIENTE: 'IA pendiente', RESUELTO: 'Resuelto', CERRADO: 'Cerrado' }
const STAGES = [
  ['Recepción', ['RECIBIDO', 'CLASIFICADO']],
  ['Búsqueda', ['EN_BUSQUEDA', 'IA_PENDIENTE', 'RESPUESTA_LISTA', 'SIN_EVIDENCIA']],
  ['Revisión', ['ESCALADO', 'EN_REVISION']],
  ['Solución', ['RESUELTO', 'CERRADO']],
]
const NEXT = { RECIBIDO: ['CLASIFICADO', 'ESCALADO'], CLASIFICADO: ['EN_BUSQUEDA', 'ESCALADO'], EN_BUSQUEDA: ['RESPUESTA_LISTA', 'ESCALADO'], IA_PENDIENTE: ['EN_BUSQUEDA', 'ESCALADO'], RESPUESTA_LISTA: ['RESUELTO', 'ESCALADO'], SIN_EVIDENCIA: ['ESCALADO'], ESCALADO: ['EN_REVISION'], EN_REVISION: ['RESUELTO'], RESUELTO: ['CERRADO'], CERRADO: [] }
const DOC_TYPES = { MANUAL: 'Manuales', SOP: 'Procedimientos (SOP)', CHECKLIST: 'Checklists', CODIGOS_ALARMA: 'Códigos de alarma', BOLETIN_TECNICO: 'Boletines técnicos', HISTORIAL_INCIDENCIAS: 'Historial de incidencias', OTRO: 'Otros' }
const fmt = (d) => d && new Date(d).toLocaleString('es-CO', { dateStyle: 'short', timeStyle: 'short' })

function useToast() {
  const [t, setT] = useState(null)
  const show = useCallback((msg, kind = 'ok') => { setT({ msg, kind }); setTimeout(() => setT(null), 4500) }, [])
  return [t, show]
}

/* ---------- Columna izquierda: base de conocimiento ---------- */
function Knowledge({ user }) {
  // El Administrador de Plataforma no tiene acceso a documentos (el backend responde 403)
  const canViewDocs = user.roles.some((r) => r !== 'ADMINISTRADOR_PLATAFORMA')
  const [docs, setDocs] = useState(null)
  const [q, setQ] = useState('')
  const [err, setErr] = useState('')
  useEffect(() => {
    if (!canViewDocs) return
    api('/documents' + qs({ size: 100, sortBy: 'title' })).then((p) => setDocs(p.content)).catch((e) => setErr(e.message))
  }, [canViewDocs])
  const groups = useMemo(() => {
    const g = {}
    ;(docs || []).filter((d) => !q || `${d.title} ${d.code}`.toLowerCase().includes(q.toLowerCase())).forEach((d) => (g[d.docType] ||= []).push(d))
    return g
  }, [docs, q])
  return (
    <aside className="panel">
      <h2 className="ptitle">Base de conocimiento</h2>
      <input className="search" placeholder="Filtrar documentos…" value={q} onChange={(e) => setQ(e.target.value)} disabled={!canViewDocs} />
      <div className="scroll">
        {!canViewDocs && <p className="muted">Tu rol administra la plataforma y no tiene acceso a la base de conocimiento.</p>}
        {canViewDocs && err && <div className="alert err">{err}</div>}
        {canViewDocs && !docs && !err && <p className="muted">Cargando documentos…</p>}
        {docs && !docs.length && <p className="muted">Aún no hay documentos registrados. El administrador documental puede registrar el primero.</p>}
        {Object.entries(groups).map(([t, list]) => (
          <details key={t} open>
            <summary>{DOC_TYPES[t] || t} <em>{list.length}</em></summary>
            <ul className="docs">
              {list.map((d) => (
                <li key={d.id} title={`${d.manufacturer || ''} ${d.compatibleModel || ''}`}>
                  <span className="dname">{d.title}</span>
                  <span className="dmeta">{d.code} · v{d.currentVersion}<i className={`st ${d.status}`}>{d.status.replace('_', ' ').toLowerCase()}</i></span>
                </li>
              ))}
            </ul>
          </details>
        ))}
      </div>
      <div className="foot">{docs ? `${docs.length} documentos disponibles` : ''}</div>
    </aside>
  )
}

/* ---------- Nueva consulta ---------- */
function NewCase({ onCreated, toast }) {
  const [plants, setPlants] = useState([]); const [lines, setLines] = useState([]); const [assets, setAssets] = useState([])
  const [f, setF] = useState({ plantId: '', lineId: '', assetId: '', symptoms: '', operationalContext: '' })
  const [files, setFiles] = useState([]); const [busy, setBusy] = useState(false); const [err, setErr] = useState('')
  useEffect(() => { api('/plants' + qs({ size: 100, active: true })).then((p) => setPlants(p.content)).catch(() => {}) }, [])
  useEffect(() => { setLines([]); if (f.plantId) api('/production-lines' + qs({ plantId: f.plantId, size: 100, active: true })).then((p) => setLines(p.content)).catch(() => {}) }, [f.plantId])
  useEffect(() => { setAssets([]); if (f.lineId) api('/assets' + qs({ lineId: f.lineId, size: 100, active: true })).then((p) => setAssets(p.content)).catch(() => {}) }, [f.lineId])
  const set = (k) => (e) => setF((s) => ({ ...s, [k]: e.target.value, ...(k === 'plantId' ? { lineId: '', assetId: '' } : k === 'lineId' ? { assetId: '' } : {}) }))
  const submit = async (e) => {
    e.preventDefault(); setBusy(true); setErr('')
    const data = { ...f, equipmentFamily: assets.find((a) => a.id === f.assetId)?.equipmentFamily || undefined, operationalContext: f.operationalContext || undefined }
    const headers = { 'Idempotency-Key': crypto.randomUUID() }
    try {
      let r
      if (files.length) {
        const form = new FormData()
        form.append('data', new Blob([JSON.stringify(data)], { type: 'application/json' }))
        files.forEach((x) => form.append('files', x))
        r = await api('/technical-queries', { method: 'POST', form, headers })
      } else r = await api('/technical-queries', { method: 'POST', body: data, headers })
      toast(`Consulta ${r.publicCode} registrada`); onCreated(r.id)
    } catch (x) { setErr(x.message) } finally { setBusy(false) }
  }
  return (
    <form className="newcase" onSubmit={submit}>
      <div className="alert warn"><b>Antes de intervenir:</b> desconecta y bloquea la energía del equipo (LOTO). Si hay riesgo inmediato para las personas, detén la línea y avisa al supervisor.</div>
      <h3>Nueva consulta técnica</h3>
      <div className="row3">
        <label>Planta<select required value={f.plantId} onChange={set('plantId')}><option value="">Selecciona…</option>{plants.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}</select></label>
        <label>Línea<select required value={f.lineId} onChange={set('lineId')} disabled={!f.plantId}><option value="">Selecciona…</option>{lines.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}</select></label>
        <label>Equipo<select required value={f.assetId} onChange={set('assetId')} disabled={!f.lineId}><option value="">Selecciona…</option>{assets.map((p) => <option key={p.id} value={p.id}>{p.code} · {p.name}</option>)}</select></label>
      </div>
      <label>¿Qué está pasando? <small>(mínimo 15 caracteres)</small><textarea required minLength={15} maxLength={4000} rows={4} value={f.symptoms} onChange={set('symptoms')} placeholder="Ej. Código de alarma E-204 al arrancar; el motor vibra y se detiene a los 10 segundos." /></label>
      <label>Contexto de operación <small>(opcional)</small><textarea rows={2} maxLength={4000} value={f.operationalContext} onChange={set('operationalContext')} placeholder="Turno, carga, cambios recientes, mantenimientos previos…" /></label>
      <label>Adjuntos <small>(fotos, PDF)</small><input type="file" multiple onChange={(e) => setFiles([...e.target.files])} /></label>
      {err && <div className="alert err" role="alert">{err}</div>}
      <button className="btn primary lg" disabled={busy}>{busy ? 'Enviando…' : 'Enviar consulta'}</button>
    </form>
  )
}

/* ---------- Acción con motivo ---------- */
function Act({ label, min = 10, placeholder, onSubmit, tone = 'ghost', textarea }) {
  const [open, setOpen] = useState(false); const [v, setV] = useState(''); const [busy, setBusy] = useState(false)
  if (!open) return <button className={`btn ${tone}`} onClick={() => setOpen(true)}>{label}</button>
  const go = async (e) => { e.preventDefault(); setBusy(true); try { await onSubmit(v); setOpen(false); setV('') } finally { setBusy(false) } }
  return (
    <form className="act" onSubmit={go}>
      {textarea ? <textarea autoFocus rows={3} minLength={min} required value={v} onChange={(e) => setV(e.target.value)} placeholder={placeholder} /> : <input autoFocus minLength={min} required value={v} onChange={(e) => setV(e.target.value)} placeholder={placeholder} />}
      <div className="row"><button className="btn primary" disabled={busy || v.trim().length < min}>{label}</button><button type="button" className="btn ghost" onClick={() => setOpen(false)}>Cancelar</button></div>
      <small className="muted">Mínimo {min} caracteres ({v.trim().length})</small>
    </form>
  )
}

function Feedback({ id, run }) {
  const [rating, setRating] = useState(5); const [resolved, setResolved] = useState(true); const [corr, setCorr] = useState('')
  return (
    <div className="act">
      <b>¿Te sirvió la atención?</b>
      <div className="row">
        <select value={rating} onChange={(e) => setRating(+e.target.value)}>{[5, 4, 3, 2, 1].map((n) => <option key={n} value={n}>{n} / 5</option>)}</select>
        <label className="chk"><input type="checkbox" checked={resolved} onChange={(e) => setResolved(e.target.checked)} /> Quedó resuelto</label>
      </div>
      <input value={corr} onChange={(e) => setCorr(e.target.value)} placeholder="Corrección propuesta (opcional)" />
      <button className="btn ghost" onClick={() => run(() => api(`/technical-queries/${id}/feedback`, { method: 'POST', body: { rating, resolved, proposedCorrection: corr || undefined } }), 'Gracias por tu valoración')}>Enviar valoración</button>
    </div>
  )
}

/* ---------- Detalle del caso (asistente) ---------- */
function CaseView({ c, wf, user, reload, toast }) {
  const has = (r) => user.roles.includes(r)
  const run = async (fn, ok) => { try { await fn(); toast(ok); reload() } catch (e) { toast(e.message, 'err') } }
  const base = `/technical-queries/${c.id}`
  const post = (p, body) => api(base + p, { method: 'POST', body })
  const stage = STAGES.findIndex(([, s]) => s.includes(c.status))
  const critical = c.riskLevel === 'CRITICO' || c.riskLevel === 'ALTO'
  const next = NEXT[c.status] || []
  const pending = wf?.reopenRequests?.find((r) => r.status === 'PENDIENTE')
  return (
    <div className="caseview">
      <div className={`alert ${critical ? 'warn' : 'info'}`}>
        <b>{critical ? `Alerta de seguridad ${c.riskLevel === 'CRITICO' ? 'crítica' : 'alta'}:` : 'Seguridad:'}</b> desconecta y bloquea la energía del equipo antes de intervenir. Sigue el procedimiento vigente de la planta.
      </div>
      <div className="chead"><h3>{c.publicCode}</h3><span className={`pill st-${c.status}`}>{STATUS[c.status]}</span>{c.riskLevel && <span className={`pill risk-${c.riskLevel}`}>Riesgo {c.riskLevel.toLowerCase()}</span>}</div>
      <div className="stepper" role="list">
        {STAGES.map(([n], i) => <div key={n} role="listitem" className={i < stage ? 'done' : i === stage ? 'now' : ''}><i /><span>Paso {i + 1}: {n}{i < stage ? ' ✓' : i === stage ? ' · en curso' : ''}</span></div>)}
      </div>
      <div className="bubble">
        <div className="bhead">Asistente IA</div>
        <p><b>Síntoma reportado:</b> {c.symptoms}</p>
        {c.operationalContext && <p><b>Contexto:</b> {c.operationalContext}</p>}
        {(c.category || c.equipmentFamily) && <p className="muted">{[c.category, c.subcategory, c.equipmentFamily].filter(Boolean).join(' · ')}</p>}
        <ul className="steps">
          {c.history.map((h, i) => <li key={i} className="ok"><span className="box">✓</span><span>{STATUS[h.toStatus]}{h.reason ? ` — ${h.reason}` : ''}</span><em>{fmt(h.createdAt)}</em></li>)}
          {next.slice(0, 2).map((s) => <li key={s}><span className="box" /><span>Siguiente posible: {STATUS[s]}</span></li>)}
        </ul>
      </div>

      {wf?.opinions?.length > 0 && <div className="bubble"><div className="bhead">Dictámenes del especialista</div>{wf.opinions.map((o) => <p key={o.id}>{o.content}<br /><small className="muted">{fmt(o.createdAt)}</small></p>)}</div>}
      {wf?.reopenRequests?.length > 0 && <div className="bubble"><div className="bhead">Reaperturas</div>{wf.reopenRequests.map((r) => <p key={r.id}><span className={`pill rs-${r.status}`}>{r.status.toLowerCase()}</span> {r.justification}{r.decisionNote ? ` — ${r.decisionNote}` : ''}</p>)}</div>}

      <div className="actions">
        {has(R.TEC) && next.includes('ESCALADO') && <Act label="Escalar a un especialista" placeholder="Motivo del escalamiento" onSubmit={(v) => run(() => post('/escalate', { reason: v }), 'Caso escalado')} tone="primary" />}
        {has(R.ESP) && c.status === 'ESCALADO' && <button className="btn primary" onClick={() => run(() => post('/review/start', {}), 'Revisión iniciada')}>Iniciar revisión</button>}
        {has(R.ESP) && c.status === 'EN_REVISION' && <>
          <Act label="Registrar dictamen" min={20} textarea placeholder="Describe el diagnóstico y las acciones recomendadas" onSubmit={(v) => run(() => post('/opinions', { content: v }), 'Dictamen registrado')} />
          <Act label="Marcar como resuelto" placeholder="Resumen de la resolución" onSubmit={(v) => run(() => post('/resolve', { reason: v }), 'Caso resuelto')} tone="primary" />
        </>}
        {has(R.ESP) && c.status === 'RESUELTO' && <Act label="Cerrar caso" placeholder="Motivo del cierre" onSubmit={(v) => run(() => post('/close', { reason: v }), 'Caso cerrado')} tone="primary" />}
        {has(R.ESP) && ['RESUELTO', 'CERRADO'].includes(c.status) && <Act label="Solicitar reapertura" min={20} textarea placeholder="Justifica por qué debe reabrirse" onSubmit={(v) => run(() => post('/reopen-requests', { justification: v }), 'Reapertura solicitada')} />}
        {has(R.SUP) && pending && <>
          <button className="btn primary" onClick={() => run(() => post(`/reopen-requests/${pending.id}/approve`, {}), 'Reapertura aprobada')}>Aprobar reapertura</button>
          <Act label="Rechazar reapertura" placeholder="Motivo del rechazo" onSubmit={(v) => run(() => post(`/reopen-requests/${pending.id}/reject`, { note: v }), 'Reapertura rechazada')} />
        </>}
      </div>
      {has(R.TEC) && <Feedback id={c.id} run={run} />}
    </div>
  )
}

/* ---------- Columna derecha: visor ---------- */
function Viewer({ c, dash, toast }) {
  const [asset, setAsset] = useState(null)
  useEffect(() => { setAsset(null); if (c) api(`/assets/${c.assetId}`).then(setAsset).catch(() => {}) }, [c?.assetId])
  const open = async (a) => {
    try {
      const res = await api(`/technical-queries/${c.id}/attachments/${a.id}`, { raw: true })
      window.open(URL.createObjectURL(await res.blob()), '_blank')
    } catch (e) { toast(e.message, 'err') }
  }
  const max = dash ? Math.max(1, ...Object.values(dash.byStatus || {})) : 1
  return (
    <aside className="panel">
      <h2 className="ptitle">Visor técnico y métricas</h2>
      <div className="viewer">
        <Engine hot={!!c} label={asset?.code || 'Equipo'} sub={asset?.name || ''} risk={c?.riskLevel} />
        {!c && <p className="muted tc">Selecciona o crea una consulta para ubicar el equipo afectado.</p>}
        {c && asset && <dl className="kv"><dt>Equipo</dt><dd>{asset.code} · {asset.name}</dd><dt>Familia</dt><dd>{asset.equipmentFamily || '—'}</dd><dt>Creado</dt><dd>{fmt(c.createdAt)}</dd></dl>}
      </div>
      {c?.attachments?.length > 0 && <div className="atts"><b>Adjuntos</b>{c.attachments.map((a) => <button key={a.id} className="btn ghost sm" onClick={() => open(a)}>{a.fileName} <small>{Math.ceil(a.sizeBytes / 1024)} KB</small></button>)}</div>}
      {dash && (
        <div className="metrics">
          <div className="mtot"><b>{dash.total}</b><span>consultas en total</span></div>
          {Object.entries(dash.byStatus || {}).filter(([, n]) => n > 0).map(([s, n]) => (
            <div className="bar" key={s}><span>{STATUS[s]}</span><i style={{ width: `${(n / max) * 100}%` }} /><em>{n}</em></div>
          ))}
        </div>
      )}
    </aside>
  )
}

/* ---------- Workspace ---------- */
export function Workspace({ user, onLogout }) {
  const [toastMsg, toast] = useToast()
  const [q, setQ] = useState(''); const [cases, setCases] = useState([]); const [dash, setDash] = useState(null)
  const [sel, setSel] = useState(null); const [detail, setDetail] = useState(null); const [wf, setWf] = useState(null)
  const [online, setOnline] = useState(null); const [creating, setCreating] = useState(false)
  const isCaseRole = [R.TEC, R.ESP, R.SUP].some((r) => user.roles.includes(r))
  const canCreate = user.roles.includes(R.TEC)
  const isAdmin = user.roles.includes('ADMINISTRADOR_PLATAFORMA')
  const hasWork = isCaseRole || user.roles.some((r) => r !== 'ADMINISTRADOR_PLATAFORMA')
  const [view, setView] = useState(isAdmin ? 'admin' : 'work')

  const loadList = useCallback(() => {
    if (!isCaseRole) return
    api('/technical-queries' + qs({ q, size: 12 })).then((p) => setCases(p.content)).catch(() => {})
    api('/metrics/dashboard').then(setDash).catch(() => {})
  }, [q, isCaseRole])
  useEffect(() => { const t = setTimeout(loadList, 250); return () => clearTimeout(t) }, [loadList])
  useEffect(() => { const ping = () => fetch((import.meta.env.VITE_API_URL || '/api/v1') + '/health').then((r) => setOnline(r.ok)).catch(() => setOnline(false)); ping(); const i = setInterval(ping, 30000); return () => clearInterval(i) }, [])

  const reload = useCallback(async () => {
    if (!sel) { setDetail(null); setWf(null); return }
    try { setDetail(await api(`/technical-queries/${sel}`)); setWf(await api(`/technical-queries/${sel}/workflow`).catch(() => null)) }
    catch (e) { toast(e.message, 'err') }
    loadList()
  }, [sel, loadList, toast])
  useEffect(() => { reload() }, [sel])

  return (
    <div className="app">
      <header className="bar-top">
        <Brand />
        {view === 'work' ? (
            <input className="gsearch" placeholder="Buscar consultas por síntoma o código…" value={q} onChange={(e) => setQ(e.target.value)} aria-label="Buscar consultas" />
        ) : <span className="gsearch-gap" />}
        <span className={`conn ${online ? 'on' : 'off'}`}>{online === null ? 'Conectando…' : online ? 'Conectado al servidor' : 'Sin conexión'}</span>
        <div className="who"><b>{user.fullName}</b><small>{user.roles.map((r) => ROLE_LABEL[r] || r).join(', ')}</small></div>
        {isAdmin && hasWork && <button className="btn sm" onClick={() => setView(view === 'admin' ? 'work' : 'admin')}>{view === 'admin' ? 'Ir a consultas' : 'Administración'}</button>}
        <button className="btn ghost sm" onClick={onLogout}>Cerrar sesión</button>
      </header>
      {view === 'admin' ? <Admin toast={toast} /> : (
      <main className="cols">
        <Knowledge user={user} />
        <section className="panel">
          <h2 className="ptitle">Asistente de diagnóstico</h2>
          {isCaseRole ? (
            <>
              <div className="chips">
                <span className="muted">Casos recientes</span>
                {cases.map((c) => <button key={c.id} className={`chip ${sel === c.id && !creating ? 'on' : ''}`} onClick={() => { setSel(c.id); setCreating(false) }} title={c.symptomsPreview}>{c.publicCode} · {STATUS[c.status]}</button>)}
                {!cases.length && <span className="muted">Aún no hay consultas{q ? ' con ese filtro' : ''}.</span>}
              </div>
              <div className="scroll grow">
                {creating && canCreate ? <NewCase toast={toast} onCreated={(id) => { setCreating(false); setSel(id) }} />
                  : detail ? <CaseView c={detail} wf={wf} user={user} reload={reload} toast={toast} />
                  : <div className="empty"><h3>Elige una consulta</h3><p>{canCreate ? 'Selecciona un caso reciente o crea una nueva consulta para empezar el diagnóstico.' : 'Selecciona un caso reciente para revisarlo.'}</p></div>}
              </div>
              {canCreate && <div className="composer"><span className="muted">Describe la falla con síntomas, códigos y contexto.</span><button className="btn primary" onClick={() => setCreating(true)}>Nueva consulta técnica</button></div>}
            </>
          ) : (
            <div className="empty"><h3>Tu rol no gestiona consultas</h3><p>Con el rol de {user.roles.map((r) => ROLE_LABEL[r] || r).join(', ')} no atiendes consultas técnicas. Las atienden técnicos, especialistas y supervisores.</p></div>
          )}
        </section>
        <Viewer c={creating ? null : detail} dash={dash} toast={toast} />
      </main>
      )}
      <ChatBot user = {user} />
      {toastMsg && <div className={`toast ${toastMsg.kind}`} role="status">{toastMsg.msg}</div>}
    </div>
  )
}
