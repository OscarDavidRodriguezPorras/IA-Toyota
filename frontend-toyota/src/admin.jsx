import { useState } from 'react'
import { api } from './api'
import { useData, Form, Filters, Error_, date, nice, opts } from './ui'

function Table({ path, cols, actions }) {
  const [page, setPage] = useState(0), [fail, setFail] = useState('')
  const { data, error, load } = useData(`${path}${path.includes('?') ? '&' : '?'}size=20&page=${page}`)
  const run = fn => fn().then(() => { setFail(''); load() }, e => setFail(e.message))
  return <><Error_ msg={error || fail} />
    <div className="scroll"><table><thead><tr>{cols.map(c => <th key={c[0]}>{c[0]}</th>)}{actions && <th />}</tr></thead>
      <tbody>{data?.content.map(r => <tr key={r.id}>{cols.map(([h, f]) => <td key={h}>{f(r)}</td>)}{actions && <td><div className="row">{actions(r, run)}</div></td>}</tr>)}</tbody></table></div>
    {data && !data.content.length && <p className="muted">No hay registros con estos filtros.</p>}
    <div className="row"><button disabled={!page} onClick={() => setPage(page - 1)}>Anterior</button>
      <button disabled={!data || page + 1 >= data.totalPages} onClick={() => setPage(page + 1)}>Siguiente</button></div></>
}
const Page = ({ title, side, sideTitle, children }) => <main className={side ? 'two' : 'one'}>
  <section className="panel"><h2>{title}</h2>{children}</section>{side && <section className="panel"><h2>{sideTitle}</h2>{side}</section>}</main>
const f = (n, label, extra) => ({ n, label, ...extra })
const sel = (n, label, options, extra) => f(n, label, { type: 'select', options, ...extra })
const clean = r => Object.fromEntries(Object.entries(r).filter(([, v]) => v != null))

const TYPES = ['MANUAL', 'SOP', 'CHECKLIST', 'CODIGOS_ALARMA', 'BOLETIN_TECNICO', 'HISTORIAL_INCIDENCIAS', 'OTRO']

function Versions({ id }) {
  const { data, error } = useData(`/documents/${id}/versions`)
  return <><Error_ msg={error} /><ul className="history">{(data?.content || data || []).map(v =>
    <li key={v.id}><b>Versión {v.version}</b><span>{v.changeNote || 'Sin nota'}</span><small>{date(v.createdAt)}</small></li>)}</ul></>
}

export function Documents({ me, cat, q }) {
  const [rev, setRev] = useState(0), [filter, setFilter] = useState(''), [open, setOpen] = useState(null)
  const admin = me.roles.includes('ADMINISTRADOR_DOCUMENTAL')
  const post = (id, action, body) => api(`/documents/${id}/${action}`, { method: 'POST', body })
  const done = () => { setOpen(null); setRev(rev + 1) }
  const fields = [f('code', 'Código'), f('title', 'Título'), sel('docType', 'Tipo', TYPES),
    sel('plantId', 'Planta', opts(cat.plants), { optional: true }),
    f('equipmentFamily', 'Familia de equipo', { optional: true }), f('manufacturer', 'Fabricante', { optional: true }),
    f('compatibleModel', 'Modelo compatible', { optional: true }), f('language', 'Idioma'),
    f('effectiveDate', 'Vigente desde', { type: 'date', optional: true }), f('expiryDate', 'Vence', { type: 'date', optional: true }),
    f('provenance', 'Procedencia')]
  const save = (path, method) => async b => { await api(path, { method, body: b }); done() }
  const d = open?.doc
  const side = open?.mode === 'edit' ? <Form key={d.id} fields={fields} initial={clean(d)} submit="Guardar cambios"
      onSubmit={b => save(`/documents/${d.id}`, 'PUT')(Object.fromEntries(fields.filter(x => b[x.n]).map(x => [x.n, b[x.n]])))} />
    : open?.mode === 'return' ? <Form fields={[f('reason', 'Motivo', { min: 10, type: 'area' })]} submit="Devolver a borrador" onSubmit={async b => { await post(d.id, 'return', b); done() }} />
    : open?.mode === 'version' ? <Form fields={[f('changeNote', 'Nota del cambio', { type: 'area', optional: true, max: 500 })]} submit="Crear versión" onSubmit={async b => { await post(d.id, 'versions', b); done() }} />
    : open?.mode === 'history' ? <Versions key={d.id} id={d.id} />
    : admin ? <Form key="new" fields={fields} initial={{ language: 'es' }} submit="Registrar documento" onSubmit={save('/documents', 'POST')} /> : null
  const show = (mode, doc) => () => setOpen({ mode, doc })
  return <Page title="Manuales y documentos" side={side} sideTitle={open ? d.code : 'Registrar'}>
    {open && <button onClick={() => setOpen(null)}>Cerrar panel</button>}
    <Filters onApply={setFilter} fields={[sel('status', 'Estado', ['BORRADOR', 'EN_REVISION', 'VIGENTE', 'OBSOLETO']), sel('docType', 'Tipo', TYPES),
      sel('plantId', 'Planta', opts(cat.plants)), f('equipmentFamily', 'Familia'), f('language', 'Idioma')]} />
    <Table key={rev + q + filter} path={`/documents?q=${encodeURIComponent(q)}&${filter}`} cols={[['Código', x => x.code], ['Título', x => x.title], ['Tipo', x => nice(x.docType)], ['Versión', x => x.currentVersion], ['Estado', x => <span className="chip">{nice(x.status)}</span>]]}
      actions={(x, run) => <>
        <button onClick={show('history', x)}>Versiones</button>
        {admin && x.status === 'BORRADOR' && <><button onClick={show('edit', x)}>Editar</button><button onClick={() => run(() => post(x.id, 'submit'))}>Enviar a revisión</button></>}
        {admin && x.status === 'EN_REVISION' && <><button onClick={() => run(() => post(x.id, 'approve'))}>Aprobar</button><button onClick={show('return', x)}>Devolver</button></>}
        {admin && x.status === 'VIGENTE' && <button onClick={() => run(() => post(x.id, 'obsolete'))}>Marcar obsoleto</button>}
        {admin && ['BORRADOR', 'VIGENTE'].includes(x.status) && <button onClick={show('version', x)}>Nueva versión</button>}
      </>} />
  </Page>
}

function Trace({ id }) {
  const { data, error } = useData(`/traceability/cases/${id}`)
  if (!data) return <><Error_ msg={error} />{!error && <p>Cargando…</p>}</>
  const list = (title, items, render) => <><h3>{title}</h3>{items.length ? <ul className="history">{items.map((x, i) => <li key={i}>{render(x)}</li>)}</ul> : <p className="muted">Sin registros.</p>}</>
  return <><p><b>{data.publicCode}</b> <span className="chip">{nice(data.status)}</span></p>
    {list('Estados', data.history, h => <><b>{nice(h.toStatus)}</b><span>{h.reason}</span><small>{date(h.createdAt)} · {h.actorId}</small></>)}
    {list('Dictámenes', data.opinions, o => <><b>{date(o.createdAt)}</b><small>Autor: {o.authorId}</small></>)}
    {list('Reaperturas', data.reopenRequests, r => <><b>{nice(r.status)}</b><span>{r.justification}</span></>)}
    {list('Eventos', data.auditEvents, e => <><b>{nice(e.eventType)}</b><small>{date(e.timestampUtc)}</small></>)}</>
}

export function Audit() {
  const [filter, setFilter] = useState(''), [trace, setTrace] = useState('')
  return <Page title="Auditoría" sideTitle="Trazabilidad de un caso" side={<>
    <Form fields={[f('caseId', 'ID del caso')]} submit="Consultar" onSubmit={async b => setTrace(b.caseId.trim())} />
    {trace && <Trace key={trace} id={trace} />}</>}>
    <Filters onApply={setFilter} fields={[f('eventType', 'Evento (código exacto)'), f('actorId', 'ID del actor'), f('entityType', 'Tipo de entidad'), f('entityId', 'ID de entidad'),
      f('correlationId', 'Correlación'), f('from', 'Desde', { type: 'datetime-local' }), f('to', 'Hasta', { type: 'datetime-local' })]} />
    <Table key={filter} path={`/audit-events?sortBy=timestampUtc&direction=desc&${filter}`} cols={[['Fecha', e => date(e.timestampUtc)], ['Evento', e => e.eventType], ['Rol', e => nice(e.role)], ['Entidad', e => e.entityType || '—'], ['Correlación', e => e.correlationId]]}
      actions={e => e.entityType === 'CASE' && <button onClick={() => setTrace(e.entityId)}>Trazabilidad</button>} />
  </Page>
}

const ROLES = ['TECNICO_MANTENIMIENTO', 'ESPECIALISTA_TECNICO', 'SUPERVISOR_PLANTA', 'ADMINISTRADOR_DOCUMENTAL', 'ADMINISTRADOR_PLATAFORMA', 'AUDITOR_SEGURIDAD']
const YESNO = [{ value: 'true', label: 'Activos' }, { value: 'false', label: 'Inactivos' }]

export function Admin({ cat }) {
  const [tab, setTab] = useState('plants'), [rev, setRev] = useState(0), [filter, setFilter] = useState(''), [edit, setEdit] = useState(null)
  const code = f('code', 'Código'), name = f('name', 'Nombre'), family = f('equipmentFamily', 'Familia de equipo'), loc = f('location', 'Ubicación', { optional: true })
  const email = f('email', 'Correo', { type: 'email' }), full = f('fullName', 'Nombre completo'), pass = n => f(n, 'Contraseña (12 a 64)', { type: 'password', min: 12, max: 64 })
  const roles = f('roles', 'Roles', { type: 'multi', options: ROLES }), plants = f('plantIds', 'Plantas', { type: 'multi', options: opts(cat.plants), optional: true })
  const assets = f('assetIds', 'Activos (vacío = todos)', { type: 'multi', options: opts(cat.assets), optional: true })
  const plantF = sel('plantId', 'Planta', opts(cat.plants)), active = sel('active', 'Estado', YESNO)
  // título, ruta, campos de alta, campos editables, filtros
  const T = {
    plants: ['Plantas', '/plants', [code, name, loc], [name, loc], [active]],
    lines: ['Líneas', '/production-lines', [plantF, code, name], [name], [plantF, active]],
    assets: ['Activos', '/assets', [sel('lineId', 'Línea', opts(cat.lines)), code, name, family], [name, family], [plantF, sel('lineId', 'Línea', opts(cat.lines)), active]],
    users: ['Usuarios', '/users', [f('username', 'Usuario'), full, email, pass('password'), roles, plants, assets], [full, email], [sel('role', 'Rol', ROLES), sel('enabled', 'Estado', YESNO)]],
  }
  const [title, path, create, editable, filters] = T[tab]
  const users = tab === 'users', flag = users ? 'enabled' : 'active'
  const done = () => { setEdit(null); setRev(rev + 1); cat.load() }
  const put = async (url, body) => { await api(url, { method: 'PUT', body }); done() }
  const body = r => ({ ...Object.fromEntries(editable.map(x => [x.n, r[x.n]])), [flag]: r[flag] })
  const sub = (title, field, url, initial) => <details key={title}><summary>{title}</summary>
    <Form fields={[field]} initial={initial} submit="Guardar" onSubmit={b => put(url, b)} /></details>
  const base = edit && `${path}/${edit.id}`
  const side = edit ? <div key={edit.id}>
      <Form fields={editable} initial={clean(Object.fromEntries(editable.map(x => [x.n, edit[x.n]])))} submit="Guardar cambios" onSubmit={b => put(base, { ...b, [flag]: edit[flag] })} />
      {users && <>{sub('Cambiar roles', roles, `${base}/roles`, { roles: [...edit.roles] })}
        {sub('Cambiar plantas', plants, `${base}/plants`, { plantIds: [...edit.plantIds] })}
        {sub('Cambiar activos', assets, `${base}/assets`, { assetIds: [...edit.assetIds] })}
        {sub('Restablecer contraseña', pass('newPassword'), `${base}/password`)}
        <p className="muted">ID para reasignar casos: {edit.id}</p></>}
      <button onClick={() => setEdit(null)}>Cancelar</button></div>
    : <Form key={tab} fields={create} submit="Registrar" onSubmit={async b => { await api(path, { method: 'POST', body: b }); done() }} />
  return <Page title={title} side={side} sideTitle={edit ? `Editar ${edit.code || edit.username}` : 'Registrar'}>
    <div className="row tabs">{Object.entries(T).map(([k, v]) => <button key={k} className={k === tab ? 'on' : ''} onClick={() => { setTab(k); setFilter(''); setEdit(null) }}>{v[0]}</button>)}</div>
    <Filters key={tab} onApply={setFilter} fields={[f('q', 'Buscar'), ...filters]} />
    <Table key={tab + rev + filter} path={`${path}?${filter}`} cols={[users ? ['Usuario', r => r.username] : ['Código', r => r.code], ['Nombre', r => r.name || r.fullName], ['Estado', r => r[flag] ? 'Activo' : 'Inactivo']]}
      actions={(r, run) => <><button onClick={() => setEdit(r)}>Editar</button>
        <button onClick={() => run(() => api(`${path}/${r.id}`, { method: 'PUT', body: body({ ...r, [flag]: !r[flag] }) }).then(cat.load))}>{r[flag] ? 'Desactivar' : 'Activar'}</button></>} />
  </Page>
}
