import { useCallback, useEffect, useRef, useState } from 'react'
import { api, qs } from './api.js'

/* Módulo de administración (rol ADMINISTRADOR_PLATAFORMA):
   usuarios, plantas, líneas de producción y activos. */

const ROLE_LABEL = {
  TECNICO_MANTENIMIENTO: 'Técnico de mantenimiento',
  ESPECIALISTA_TECNICO: 'Especialista técnico',
  SUPERVISOR_PLANTA: 'Supervisor de planta',
  ADMINISTRADOR_DOCUMENTAL: 'Admin. documental',
  ADMINISTRADOR_PLATAFORMA: 'Admin. de plataforma',
  AUDITOR_SEGURIDAD: 'Auditor de seguridad',
}
const ROLE_LIST = Object.keys(ROLE_LABEL)
const CODE_HINT = 'Letras, números, punto, guion o guion bajo. Sin espacios.'
const CODE_PATTERN = '[A-Za-z0-9._\\-]+'

/* ---------- utilidades ---------- */

/** Carga una página de resultados; ignora respuestas que llegan fuera de orden. */
function usePage(path, params) {
  const key = path + qs(params)
  const seq = useRef(0)
  const [st, setSt] = useState({ items: [], total: 0, loading: true, error: '' })
  const load = useCallback(() => {
    const id = ++seq.current
    setSt((s) => ({ ...s, loading: true, error: '' }))
    return api(key)
      .then((p) => id === seq.current && setSt({ items: p.content, total: p.totalElements, loading: false, error: '' }))
      .catch((e) => id === seq.current && setSt((s) => ({ ...s, loading: false, error: e.message })))
  }, [key])
  useEffect(() => { const t = setTimeout(load, 200); return () => clearTimeout(t) }, [load])
  return [st, load]
}

const sameSet = (a, b) => {
  const x = [...a].sort(); const y = [...b].sort()
  return x.length === y.length && x.every((v, i) => v === y[i])
}

function genPass() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789'
  const sym = '!@#$%*-_'
  const a = new Uint32Array(16); crypto.getRandomValues(a)
  const b = new Uint32Array(2); crypto.getRandomValues(b)
  return [...a].map((n) => chars[n % chars.length]).join('') + sym[b[0] % sym.length] + (b[1] % 10)
}

const plantName = (o, id) => o.plants.find((p) => p.id === id)?.name || '—'
const lineName = (o, id) => o.lines.find((l) => l.id === id)?.name || '—'

/* ---------- piezas pequeñas ---------- */

function Field({ label, hint, children }) {
  return <label>{label}{hint && <small>{hint}</small>}{children}</label>
}

function Checks({ options, value, onChange, empty }) {
  if (!options.length) return <p className="hint">{empty}</p>
  const set = new Set(value)
  const toggle = (v) => { const n = new Set(set); n.has(v) ? n.delete(v) : n.add(v); onChange([...n]) }
  return (
    <div className="checks">
      {options.map((o) => (
        <label key={o.value}>
          <input type="checkbox" checked={set.has(o.value)} onChange={() => toggle(o.value)} />
          <span>{o.label}{o.sub && <small>{o.sub}</small>}</span>
        </label>
      ))}
    </div>
  )
}

function Toolbar({ q, setQ, placeholder, all, setAll, allLabel, total, shown, children }) {
  return (
    <div className="tools">
      <input className="tsearch" placeholder={placeholder} value={q} onChange={(e) => setQ(e.target.value)} aria-label={placeholder} />
      {children}
      <label className="inline"><input type="checkbox" checked={all} onChange={(e) => setAll(e.target.checked)} />{allLabel}</label>
      <span className="hint">{shown < total ? `Mostrando ${shown} de ${total}. Usa el buscador para acotar.` : `${total} en total`}</span>
    </div>
  )
}

/* ---------- catálogo: plantas, líneas y activos ---------- */

const CATALOGS = {
  plants: {
    path: '/plants', title: 'Plantas', created: 'Planta creada', updated: 'Planta actualizada', off: 'Planta desactivada',
    newLabel: 'Nueva planta', search: 'Buscar por código o nombre…',
    blank: { code: '', name: '', location: '', active: true },
    toForm: (i) => ({ code: i.code, name: i.name, location: i.location || '', active: i.active }),
    fields: () => [
      { key: 'code', label: 'Código', hint: CODE_HINT, createOnly: true, max: 30 },
      { key: 'name', label: 'Nombre', max: 160 },
      { key: 'location', label: 'Ubicación', optional: true, max: 255 },
    ],
    cols: [['Código', (i) => <b>{i.code}</b>], ['Nombre', (i) => i.name], ['Ubicación', (i) => i.location || '—']],
  },
  lines: {
    path: '/production-lines', title: 'Líneas de producción', created: 'Línea creada', updated: 'Línea actualizada', off: 'Línea desactivada',
    newLabel: 'Nueva línea', search: 'Buscar por código o nombre…',
    blank: { plantId: '', code: '', name: '', active: true },
    toForm: (i) => ({ plantId: i.plantId, code: i.code, name: i.name, active: i.active }),
    fields: (o) => [
      { key: 'plantId', label: 'Planta', createOnly: true, options: o.plants.filter((p) => p.active).map((p) => ({ value: p.id, label: `${p.name} (${p.code})` })), empty: 'Primero crea una planta en la pestaña Plantas.' },
      { key: 'code', label: 'Código', hint: CODE_HINT, createOnly: true, max: 30 },
      { key: 'name', label: 'Nombre', max: 160 },
    ],
    cols: [['Código', (i) => <b>{i.code}</b>], ['Nombre', (i) => i.name], ['Planta', (i, o) => plantName(o, i.plantId)]],
  },
  assets: {
    path: '/assets', title: 'Activos', created: 'Activo creado', updated: 'Activo actualizado', off: 'Activo desactivado',
    newLabel: 'Nuevo activo', search: 'Buscar por código o nombre…',
    blank: { lineId: '', code: '', name: '', equipmentFamily: '', active: true },
    toForm: (i) => ({ lineId: i.lineId, code: i.code, name: i.name, equipmentFamily: i.equipmentFamily, active: i.active }),
    fields: (o) => [
      { key: 'lineId', label: 'Línea de producción', createOnly: true, options: o.lines.filter((l) => l.active).map((l) => ({ value: l.id, label: `${plantName(o, l.plantId)} · ${l.name}` })), empty: 'Primero crea una línea en la pestaña Líneas de producción.' },
      { key: 'code', label: 'Código', hint: CODE_HINT, createOnly: true, max: 40 },
      { key: 'name', label: 'Nombre', max: 160 },
      { key: 'equipmentFamily', label: 'Familia de equipo', hint: 'Por ejemplo: Prensas, Robots de soldadura. Se usa para buscar documentos compatibles.', max: 120 },
    ],
    cols: [['Código', (i) => <b>{i.code}</b>], ['Nombre', (i) => i.name], ['Familia', (i) => i.equipmentFamily], ['Línea', (i, o) => lineName(o, i.lineId)]],
  },
}

function CatalogTab({ cfg, opts, toast, refresh }) {
  const [q, setQ] = useState('')
  const [all, setAll] = useState(false)
  const [data, reload] = usePage(cfg.path, { q, size: 100, active: all ? undefined : true })
  const [sel, setSel] = useState(null)
  const [f, setF] = useState(cfg.blank)
  const [busy, setBusy] = useState(false)
  const [err, setErr] = useState('')
  const fields = cfg.fields(opts)

  const pick = (item) => { setSel(item); setF(item ? cfg.toForm(item) : cfg.blank); setErr('') }
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })

  const submit = async (e) => {
    e.preventDefault(); setBusy(true); setErr('')
    try {
      if (sel) {
        const body = { active: f.active }
        fields.filter((x) => !x.createOnly).forEach((x) => { const v = f[x.key].trim(); body[x.key] = v === '' && x.optional ? null : v })
        const r = await api(`${cfg.path}/${sel.id}`, { method: 'PUT', body })
        toast(cfg.updated); pick(r)
      } else {
        const body = {}
        fields.forEach((x) => { const v = f[x.key].trim(); if (v || !x.optional) body[x.key] = v })
        await api(cfg.path, { method: 'POST', body })
        toast(cfg.created); pick(null)
      }
      reload(); refresh()
    } catch (x) { setErr(x.message) } finally { setBusy(false) }
  }

  const deactivate = async (item) => {
    if (!window.confirm(`¿Desactivar ${item.code}? Dejará de aparecer en las listas, pero su historial se conserva.`)) return
    try {
      await api(`${cfg.path}/${item.id}`, { method: 'DELETE' })
      toast(cfg.off); if (sel?.id === item.id) pick(null)
      reload(); refresh()
    } catch (x) { toast(x.message, 'err') }
  }

  return (
    <div className="agrid">
      <section className="panel">
        <h2 className="ptitle">{cfg.title}</h2>
        <Toolbar q={q} setQ={setQ} placeholder={cfg.search} all={all} setAll={setAll} allLabel="Incluir desactivados" total={data.total} shown={data.items.length}>
          <button className="btn primary sm" onClick={() => pick(null)}>{cfg.newLabel}</button>
        </Toolbar>
        {data.error && <div className="alert err">{data.error}</div>}
        <div className="scroll grow">
          <table className="tbl">
            <thead><tr>{cfg.cols.map(([h]) => <th key={h}>{h}</th>)}<th>Estado</th><th /></tr></thead>
            <tbody>
              {data.items.map((i) => (
                <tr key={i.id} className={sel?.id === i.id ? 'sel' : ''} onClick={() => pick(i)}>
                  {cfg.cols.map(([h, cell]) => <td key={h}>{cell(i, opts)}</td>)}
                  <td><span className={`badge ${i.active ? 'ok' : 'off'}`}>{i.active ? 'Activo' : 'Desactivado'}</span></td>
                  <td className="act">{i.active && <button className="btn ghost sm" onClick={(e) => { e.stopPropagation(); deactivate(i) }}>Desactivar</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
          {!data.loading && !data.items.length && !data.error && <p className="hint">No hay registros todavía. Usa «{cfg.newLabel}» para crear el primero.</p>}
          {data.loading && <p className="hint">Cargando…</p>}
        </div>
      </section>

      <section className="panel">
        <h2 className="ptitle">{sel ? `Editar ${sel.code}` : cfg.newLabel}</h2>
        <form className="form scroll grow" onSubmit={submit}>
          {fields.map((x) => (
            <Field key={x.key} label={x.label} hint={x.hint}>
              {x.options ? (
                <>
                  <select value={f[x.key]} onChange={set(x.key)} disabled={!!sel && x.createOnly} required>
                    <option value="">Selecciona…</option>
                    {x.options.map((o) => <option key={o.value} value={o.value}>{o.label}</option>)}
                    {sel && x.createOnly && !x.options.some((o) => o.value === f[x.key]) && <option value={f[x.key]}>Actual</option>}
                  </select>
                  {!x.options.length && !sel && <small className="warn-text">{x.empty}</small>}
                </>
              ) : (
                <input value={f[x.key]} onChange={set(x.key)} disabled={!!sel && x.createOnly} required={!x.optional} maxLength={x.max}
                  pattern={x.key === 'code' ? CODE_PATTERN : undefined} title={x.key === 'code' ? CODE_HINT : undefined} />
              )}
            </Field>
          ))}
          {sel && <label className="inline"><input type="checkbox" checked={f.active} onChange={(e) => setF({ ...f, active: e.target.checked })} />Activo</label>}
          {err && <div className="alert err" role="alert">{err}</div>}
          <div className="row">
            <button className="btn primary" disabled={busy}>{busy ? 'Guardando…' : sel ? 'Guardar cambios' : 'Crear'}</button>
            {sel && <button type="button" className="btn ghost" onClick={() => pick(null)}>Cancelar</button>}
          </div>
        </form>
      </section>
    </div>
  )
}

/* ---------- usuarios ---------- */

const BLANK_USER = { username: '', email: '', fullName: '', password: '', roles: [], plantIds: [], assetIds: [], enabled: true }

function UsersTab({ opts, toast }) {
  const [q, setQ] = useState('')
  const [role, setRole] = useState('')
  const [all, setAll] = useState(false)
  const [data, reload] = usePage('/users', { q, role, size: 100, enabled: all ? undefined : true })
  const [sel, setSel] = useState(null)
  const [f, setF] = useState(BLANK_USER)
  const [show, setShow] = useState(false)
  const [busy, setBusy] = useState(false)
  const [err, setErr] = useState('')
  const [made, setMade] = useState(null)
  const [newPass, setNewPass] = useState('')

  const pick = (u) => {
    setSel(u); setErr(''); setNewPass(''); setShow(false)
    setF(u ? { username: u.username, email: u.email, fullName: u.fullName, password: '', roles: [...u.roles], plantIds: [...u.plantIds], assetIds: [...u.assetIds], enabled: u.enabled } : BLANK_USER)
  }
  const set = (k) => (e) => setF({ ...f, [k]: e.target.value })

  const plantOptions = opts.plants.filter((p) => p.active || f.plantIds.includes(p.id)).map((p) => ({ value: p.id, label: p.name, sub: p.code }))
  const assetOptions = opts.assets.filter((a) => f.plantIds.includes(a.plantId) && (a.active || f.assetIds.includes(a.id)))
    .map((a) => ({ value: a.id, label: a.name, sub: `${a.code} · ${lineName(opts, a.lineId)}` }))
  const onPlants = (ids) => setF({ ...f, plantIds: ids, assetIds: f.assetIds.filter((id) => opts.assets.some((a) => a.id === id && ids.includes(a.plantId))) })

  const submit = async (e) => {
    e.preventDefault(); setErr('')
    if (!f.roles.length) { setErr('Elige al menos un rol.'); return }
    setBusy(true)
    try {
      if (!sel) {
        const body = { username: f.username.trim(), email: f.email.trim(), fullName: f.fullName.trim(), password: f.password, roles: f.roles, plantIds: f.plantIds, assetIds: f.assetIds }
        await api('/users', { method: 'POST', body })
        setMade({ username: body.username, password: body.password })
        toast('Usuario creado'); pick(null)
      } else {
        let u = sel
        if (f.email.trim() !== sel.email || f.fullName.trim() !== sel.fullName || f.enabled !== sel.enabled) {
          u = await api(`/users/${sel.id}`, { method: 'PUT', body: { email: f.email.trim(), fullName: f.fullName.trim(), enabled: f.enabled } })
        }
        if (!sameSet(f.plantIds, sel.plantIds)) u = await api(`/users/${sel.id}/plants`, { method: 'PUT', body: { plantIds: f.plantIds } })
        if (!sameSet(f.assetIds, sel.assetIds)) u = await api(`/users/${sel.id}/assets`, { method: 'PUT', body: { assetIds: f.assetIds } })
        if (!sameSet(f.roles, sel.roles)) u = await api(`/users/${sel.id}/roles`, { method: 'PUT', body: { roles: f.roles } })
        toast('Usuario actualizado'); pick(u)
      }
      reload()
    } catch (x) { setErr(x.message); reload() } finally { setBusy(false) }
  }

  const disable = async (u) => {
    if (!window.confirm(`¿Deshabilitar a ${u.username}? No podrá iniciar sesión. Podrás habilitarlo de nuevo desde su ficha.`)) return
    try { await api(`/users/${u.id}`, { method: 'DELETE' }); toast('Usuario deshabilitado'); if (sel?.id === u.id) pick(null); reload() }
    catch (x) { toast(x.message, 'err') }
  }

  const resetPass = async () => {
    setErr('')
    try { await api(`/users/${sel.id}/password`, { method: 'PUT', body: { newPassword: newPass } }); setMade({ username: sel.username, password: newPass }); setNewPass(''); toast('Contraseña restablecida') }
    catch (x) { setErr(x.message) }
  }

  const copy = (m) => navigator.clipboard?.writeText(`Usuario: ${m.username}\nContraseña: ${m.password}`).then(() => toast('Credenciales copiadas')).catch(() => toast('No se pudo copiar', 'err'))

  return (
    <div className="agrid">
      <section className="panel">
        <h2 className="ptitle">Usuarios</h2>
        <Toolbar q={q} setQ={setQ} placeholder="Buscar por usuario, nombre o correo…" all={all} setAll={setAll} allLabel="Incluir deshabilitados" total={data.total} shown={data.items.length}>
          <select className="tsel" value={role} onChange={(e) => setRole(e.target.value)} aria-label="Filtrar por rol">
            <option value="">Todos los roles</option>
            {ROLE_LIST.map((r) => <option key={r} value={r}>{ROLE_LABEL[r]}</option>)}
          </select>
          <button className="btn primary sm" onClick={() => pick(null)}>Nuevo usuario</button>
        </Toolbar>
        {made && (
          <div className="alert info">
            <div><b>Entrega estas credenciales.</b> La contraseña no se vuelve a mostrar.</div>
            <div className="creds">Usuario: <code>{made.username}</code> · Contraseña: <code>{made.password}</code></div>
            <div className="row"><button className="btn sm" onClick={() => copy(made)}>Copiar</button><button className="btn ghost sm" onClick={() => setMade(null)}>Cerrar</button></div>
          </div>
        )}
        {data.error && <div className="alert err">{data.error}</div>}
        <div className="scroll grow">
          <table className="tbl">
            <thead><tr><th>Usuario</th><th>Roles</th><th>Alcance</th><th>Estado</th><th /></tr></thead>
            <tbody>
              {data.items.map((u) => (
                <tr key={u.id} className={sel?.id === u.id ? 'sel' : ''} onClick={() => pick(u)}>
                  <td><b>{u.username}</b><small className="sub">{u.fullName}</small></td>
                  <td>{u.roles.map((r) => <span key={r} className="badge">{ROLE_LABEL[r] || r}</span>)}</td>
                  <td>{u.plantIds.length ? `${u.plantIds.length} ${u.plantIds.length === 1 ? 'planta' : 'plantas'}` : '—'}</td>
                  <td><span className={`badge ${u.enabled ? 'ok' : 'off'}`}>{u.enabled ? 'Activo' : 'Deshabilitado'}</span></td>
                  <td className="act">{u.enabled && <button className="btn ghost sm" onClick={(e) => { e.stopPropagation(); disable(u) }}>Deshabilitar</button>}</td>
                </tr>
              ))}
            </tbody>
          </table>
          {!data.loading && !data.items.length && !data.error && <p className="hint">No hay usuarios con ese filtro.</p>}
          {data.loading && <p className="hint">Cargando…</p>}
        </div>
      </section>

      <section className="panel">
        <h2 className="ptitle">{sel ? `Editar ${sel.username}` : 'Nuevo usuario'}</h2>
        <form className="form scroll grow" onSubmit={submit}>
          <Field label="Usuario" hint="De 3 a 80 caracteres: letras, números, punto, guion o guion bajo.">
            <input value={f.username} onChange={set('username')} disabled={!!sel} required pattern="[A-Za-z0-9._\-]{3,80}" maxLength={80} autoComplete="off" />
          </Field>
          <Field label="Nombre completo"><input value={f.fullName} onChange={set('fullName')} required maxLength={160} /></Field>
          <Field label="Correo"><input type="email" value={f.email} onChange={set('email')} required maxLength={160} /></Field>
          {!sel && (
            <Field label="Contraseña inicial" hint="Entre 12 y 64 caracteres.">
              <div className="row nowrap">
                <input type={show ? 'text' : 'password'} value={f.password} onChange={set('password')} required minLength={12} maxLength={64} autoComplete="new-password" />
                <button type="button" className="btn sm" onClick={() => { setF({ ...f, password: genPass() }); setShow(true) }}>Generar</button>
                <button type="button" className="btn ghost sm" onClick={() => setShow(!show)}>{show ? 'Ocultar' : 'Ver'}</button>
              </div>
            </Field>
          )}
          <Field label="Roles" hint="Define qué puede hacer en la plataforma.">
            <Checks options={ROLE_LIST.map((r) => ({ value: r, label: ROLE_LABEL[r] }))} value={f.roles} onChange={(v) => setF({ ...f, roles: v })} />
          </Field>
          <Field label="Plantas asignadas" hint="Técnico, especialista y supervisor solo ven lo de sus plantas.">
            <Checks options={plantOptions} value={f.plantIds} onChange={onPlants} empty="No hay plantas. Créalas en la pestaña Plantas." />
          </Field>
          <Field label="Activos asignados (opcional)" hint="Si no eliges ninguno, tiene acceso a todos los activos de sus plantas.">
            <Checks options={assetOptions} value={f.assetIds} onChange={(v) => setF({ ...f, assetIds: v })} empty={f.plantIds.length ? 'Estas plantas aún no tienen activos.' : 'Elige primero una planta.'} />
          </Field>
          {sel && <label className="inline"><input type="checkbox" checked={f.enabled} onChange={(e) => setF({ ...f, enabled: e.target.checked })} />Cuenta habilitada</label>}
          {err && <div className="alert err" role="alert">{err}</div>}
          <div className="row">
            <button className="btn primary" disabled={busy}>{busy ? 'Guardando…' : sel ? 'Guardar cambios' : 'Crear usuario'}</button>
            {sel && <button type="button" className="btn ghost" onClick={() => pick(null)}>Cancelar</button>}
          </div>
          {sel && (
            <div className="reset">
              <Field label="Restablecer contraseña" hint="Entre 12 y 64 caracteres. La sesión actual del usuario deja de ser válida.">
                <div className="row nowrap">
                  <input type="text" value={newPass} onChange={(e) => setNewPass(e.target.value)} minLength={12} maxLength={64} autoComplete="off" />
                  <button type="button" className="btn sm" onClick={() => setNewPass(genPass())}>Generar</button>
                </div>
              </Field>
              <button type="button" className="btn sm" disabled={newPass.length < 12} onClick={resetPass}>Restablecer</button>
            </div>
          )}
        </form>
      </section>
    </div>
  )
}

/* ---------- contenedor ---------- */

const TABS = [['users', 'Usuarios'], ['plants', 'Plantas'], ['lines', 'Líneas de producción'], ['assets', 'Activos']]

export function Admin({ toast }) {
  const [tab, setTab] = useState('users')
  const [pl, rp] = usePage('/plants', { size: 100 })
  const [li, rl] = usePage('/production-lines', { size: 100 })
  const [ast, ra] = usePage('/assets', { size: 100 })
  const refresh = useCallback(() => { rp(); rl(); ra() }, [rp, rl, ra])
  const opts = { plants: pl.items, lines: li.items, assets: ast.items }

  return (
    <div className="admin">
      <div className="atabs" role="tablist" aria-label="Administración">
        {TABS.map(([k, label]) => (
          <button key={k} role="tab" aria-selected={tab === k} className={`atab ${tab === k ? 'on' : ''}`} onClick={() => setTab(k)}>{label}</button>
        ))}
      </div>
      {tab === 'users'
        ? <UsersTab opts={opts} toast={toast} />
        : <CatalogTab key={tab} cfg={CATALOGS[tab]} opts={opts} toast={toast} refresh={refresh} />}
    </div>
  )
}
