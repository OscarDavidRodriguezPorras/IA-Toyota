import { useEffect, useRef, useState } from 'react'
import { api } from './api'
import { useData, Form, Error_, Filters, date, nice, opts } from './ui'

const STATES = ['RECIBIDO', 'CLASIFICADO', 'EN_BUSQUEDA', 'RESPUESTA_LISTA', 'SIN_EVIDENCIA', 'ESCALADO', 'EN_REVISION', 'IA_PENDIENTE', 'RESUELTO', 'CERRADO']
const STEPS = ['RECIBIDO', 'ESCALADO', 'EN_REVISION', 'RESUELTO', 'CERRADO']

export default function Cases({ me, cat, q }) {
  const [filter, setFilter] = useState(''), [page, setPage] = useState(0), [sel, setSel] = useState(null)
  useEffect(() => { setPage(0) }, [q])
  const list = useData(`/technical-queries?size=20&page=${page}&sortBy=createdAt&direction=desc&q=${encodeURIComponent(q)}&${filter}`)
  const metrics = useData('/metrics/dashboard')
  const refresh = () => { list.load(); metrics.load() }
  const tech = me.roles.includes('TECNICO_MANTENIMIENTO')
  return <main className="three">
    <section className="panel"><h2>Incidencias</h2>
      {tech && <button className="dashed" onClick={() => setSel('new')}>+ Nueva incidencia</button>}
      <details><summary>Filtros</summary><Filters onApply={x => { setFilter(x); setPage(0) }} fields={[
        { n: 'status', label: 'Estado', options: STATES }, { n: 'plantId', label: 'Planta', options: opts(cat.plants) },
        { n: 'riskLevel', label: 'Riesgo', options: ['BAJO', 'MEDIO', 'ALTO', 'CRITICO'] }, { n: 'category', label: 'Categoría' }]} /></details>
      <Error_ msg={list.error} />
      {list.data?.content.length === 0 && <p className="muted">No hay incidencias con estos filtros.</p>}
      {list.data?.content.map(c => <button key={c.id} className={`item ${sel === c.id ? 'on' : ''}`} onClick={() => setSel(c.id)}>
        <b>{c.publicCode}</b><span>{c.symptomsPreview}</span><small>{nice(c.status)} · {date(c.createdAt)}</small></button>)}
      {list.data?.totalPages > 1 && <div className="row"><button disabled={!page} onClick={() => setPage(page - 1)}>Anterior</button>
        <button disabled={page + 1 >= list.data.totalPages} onClick={() => setPage(page + 1)}>Siguiente</button></div>}
    </section>
    {sel === 'new' ? <NewCase cat={cat} done={id => { setSel(id); refresh() }} />
      : sel ? <Detail key={sel} id={sel} me={me} cat={cat} changed={refresh} />
      : <section className="panel wide"><h2>Resumen</h2>
          <div className="stats"><div><strong>{metrics.data?.total ?? '—'}</strong>Total</div>
            {Object.entries(metrics.data?.byStatus || {}).filter(([, n]) => n).map(([s, n]) => <div key={s}><strong>{n}</strong>{nice(s)}</div>)}</div>
          <Error_ msg={metrics.error} /><p className="muted">Selecciona una incidencia para ver su diagnóstico.</p></section>}
  </main>
}

function NewCase({ cat, done }) {
  const [v, setV] = useState({}), [files, setFiles] = useState([])
  const key = useRef(crypto.randomUUID())
  const renew = () => { key.current = crypto.randomUUID() }
  const fields = [
    { n: 'plantId', label: 'Planta', type: 'select', options: opts(cat.plants) },
    { n: 'lineId', label: 'Línea', type: 'select', options: opts(cat.lines.filter(l => l.plantId === v.plantId)) },
    { n: 'assetId', label: 'Activo', type: 'select', options: opts(cat.assets.filter(a => a.lineId === v.lineId)) },
    { n: 'symptoms', label: 'Síntomas (mínimo 15 caracteres)', type: 'area', min: 15, max: 4000 },
    { n: 'operationalContext', label: 'Contexto de operación', type: 'area', optional: true, max: 4000 }]
  const create = async body => {
    let payload = body
    if (files.length) {
      if (files.length > 3 || files.some(f => f.size > 10485760)) throw new Error('Máximo 3 archivos de 10 MB cada uno.')
      payload = new FormData()
      payload.append('data', new Blob([JSON.stringify(body)], { type: 'application/json' }))
      files.forEach(f => payload.append('files', f))
    }
    const c = await api('/technical-queries', { method: 'POST', body: payload, headers: { 'Idempotency-Key': key.current } })
    done(c.id)
  }
  return <section className="panel wide"><h2>Nueva incidencia</h2>
    <label>Evidencias (PDF, JPG o PNG)<input type="file" multiple accept=".pdf,.jpg,.jpeg,.png" onChange={e => { setFiles([...e.target.files]); renew() }} /></label>
    <Form fields={fields} submit="Registrar incidencia" onSubmit={create} onChange={next => { setV(next); renew() }} />
  </section>
}

function Detail({ id, me, cat, changed }) {
  const base = `/technical-queries/${id}`
  const { data: c, error, load } = useData(base)
  const has = r => me.roles.includes(r)
  const staff = has('ESPECIALISTA_TECNICO') || has('SUPERVISOR_PLANTA')
  const flow = useData(staff ? `${base}/workflow` : null)
  const [fail, setFail] = useState('')
  if (!c) return <section className="panel wide"><Error_ msg={error} />{!error && <p>Cargando…</p>}</section>
  const post = async (path, body = {}) => { await api(base + path, { method: 'POST', body }); load(); flow.load(); changed() }
  const download = async a => {
    try {
      const url = URL.createObjectURL(await api(`${base}/attachments/${a.id}`, { blob: true }))
      Object.assign(document.createElement('a'), { href: url, download: a.fileName }).click()
      setTimeout(() => URL.revokeObjectURL(url), 1000)
    } catch (e) { setFail(e.message) }
  }
  const act = (title, path, fields = [], map) => <details key={title}><summary>{title}</summary>
    <Form fields={fields} submit={title} onSubmit={b => post(path, map ? map(b) : b)} /></details>
  const text = (n, label, min, optional) => [{ n, label, type: 'area', min, optional }]
  const esp = has('ESPECIALISTA_TECNICO'), s = c.status
  const step = STEPS.indexOf(s)
  const asset = cat.assets.find(a => a.id === c.assetId)
  return <>
    <section className="panel"><h2>{c.publicCode}</h2>
      <div className="alert"><b>Antes de intervenir el equipo</b>Verifica el bloqueo y etiquetado (LOTO) y los procedimientos oficiales de la planta.</div>
      <ol className="steps">{STEPS.map((x, i) => <li key={x} className={i <= step ? 'done' : ''}>{nice(x)}</li>)}</ol>
      <p><span className="chip">{nice(s)}</span> {c.riskLevel && <span className="chip warn">Riesgo {nice(c.riskLevel)}</span>}</p>
      <h3>Síntomas</h3><p>{c.symptoms}</p>
      {c.operationalContext && <><h3>Contexto de operación</h3><p>{c.operationalContext}</p></>}
      {flow.data?.opinions.map(o => <div className="opinion" key={o.id}><b>Dictamen · {date(o.createdAt)}</b><p>{o.content}</p></div>)}
      {flow.data?.assignment && <p className="muted">Responsable: {flow.data.assignment.assigneeId === me.id ? 'tú' : flow.data.assignment.assigneeId}</p>}
      {has('SUPERVISOR_PLANTA') && ['ESCALADO', 'EN_REVISION', 'RESUELTO'].includes(s) && act('Reasignar responsable', '/assignments', [
        { n: 'assigneeId', label: 'ID del especialista (lo da el administrador)' }, { n: 'note', label: 'Nota', optional: true, max: 500 }])}
      {has('TECNICO_MANTENIMIENTO') && c.reporterId === me.id && !['ESCALADO', 'EN_REVISION', 'RESUELTO', 'CERRADO'].includes(s) &&
        act('Escalar a especialista', '/escalate', text('reason', 'Motivo', 10))}
      {has('TECNICO_MANTENIMIENTO') && act('Enviar valoración', '/feedback', [
        { n: 'rating', label: 'Utilidad (1 a 5)', type: 'select', options: ['1', '2', '3', '4', '5'] },
        { n: 'resolved', label: '¿Se resolvió?', type: 'select', options: [{ value: 'true', label: 'Sí' }, { value: 'false', label: 'No' }] },
        ...text('proposedCorrection', 'Corrección propuesta', 0, true)], b => ({ ...b, rating: +b.rating, resolved: b.resolved === 'true' }))}
      {esp && s === 'ESCALADO' && act('Iniciar revisión', '/review/start')}
      {esp && s === 'EN_REVISION' && act('Registrar dictamen', '/opinions', text('content', 'Dictamen', 20))}
      {esp && s === 'EN_REVISION' && act('Resolver incidencia', '/resolve', text('reason', 'Nota', 0, true))}
      {esp && s === 'RESUELTO' && act('Cerrar incidencia', '/close', text('reason', 'Nota', 0, true))}
      {esp && ['RESUELTO', 'CERRADO'].includes(s) && act('Solicitar reapertura', '/reopen-requests', text('justification', 'Justificación', 20))}
      {has('SUPERVISOR_PLANTA') && flow.data?.reopenRequests.filter(r => r.status === 'PENDIENTE').map(r => <div key={r.id}>
        <p className="opinion">Reapertura solicitada: {r.justification}</p>
        {act('Aprobar reapertura', `/reopen-requests/${r.id}/approve`, text('note', 'Nota', 0, true))}
        {act('Rechazar reapertura', `/reopen-requests/${r.id}/reject`, text('note', 'Nota', 0, true))}</div>)}
    </section>
    <section className="panel"><h2>Equipo y evidencias</h2>
      <h3>{asset ? `${asset.code} · ${asset.name}` : 'Activo'}</h3><p className="muted">{c.equipmentFamily}</p>
      <h3>Adjuntos</h3><Error_ msg={fail} />
      {c.attachments.length ? c.attachments.map(a => <button className="item" key={a.id} onClick={() => download(a)}><b>{a.fileName}</b><small>{Math.ceil(a.sizeBytes / 1024)} KB · Descargar</small></button>) : <p className="muted">Sin adjuntos.</p>}
      <h3>Historial</h3><ul className="history">{c.history.map((h, i) => <li key={i}><b>{nice(h.toStatus)}</b><span>{h.reason}</span><small>{date(h.createdAt)}</small></li>)}</ul>
    </section>
  </>
}
