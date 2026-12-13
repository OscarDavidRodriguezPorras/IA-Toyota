import { useCallback, useEffect, useMemo, useState } from 'react'
import { api, qs, setToken, hasToken, setOnUnauthorized } from './api.js'
import { Engine } from './Engine.jsx'
import { Workspace } from './Workspace.jsx'

export const Logo = ({ size = 34 }) => (
  <svg width={size} height={size} viewBox="0 0 40 40" aria-hidden="true">
    <path d="M20 3 4 35h9l7-15 7 15h9z" fill="#2ec4ff" opacity=".9" />
    <path d="M20 3 13 35h7z" fill="#0a6fa6" />
  </svg>
)

export function Brand() {
  return (
    <div className="brand">
      <Logo />
      <div>
        <b>AUTO-IA <span>PRO</span></b>
        <small>Plataforma de diagnóstico técnico</small>
      </div>
    </div>
  )
}

function Landing({ onLogin }) {
  const cards = [
    ['Consultas técnicas guiadas', 'Reporta una falla con su síntoma, planta, línea y equipo. El caso se clasifica por riesgo y sigue un flujo claro hasta su cierre.', 'Adjuntos y trazabilidad'],
    ['Biblioteca documental vigente', 'Manuales, SOP, checklists y códigos de alarma con versiones y estado de aprobación. Solo se consulta lo vigente.', 'Versiones controladas'],
    ['Revisión de especialistas', 'Los casos escalados reciben dictamen de un especialista, con reapertura aprobada por el supervisor.', 'Auditoría completa'],
  ]
  return (
    <div className="landing">
      <header className="topnav">
        <Brand />
        <nav><a href="#soluciones">Soluciones</a><a href="#soluciones">Seguridad</a></nav>
        <div className="grow" />
        <button className="btn ghost" onClick={onLogin}>Iniciar sesión</button>
        <button className="btn primary" onClick={onLogin}>Entrar a la plataforma</button>
      </header>
      <section className="hero">
        <div>
          <span className="pill">Para talleres, plantas y flotas</span>
          <h1>Diagnóstico mecánico inteligente, caso por caso</h1>
          <p>Convierte la documentación técnica en respuestas claras. Registra fallas, sigue cada paso con advertencias de seguridad y deja evidencia de todo lo que se hizo.</p>
          <div className="row">
            <button className="btn primary lg" onClick={onLogin}>Probar el asistente</button>
            <button className="btn ghost lg" onClick={onLogin}>Ver el panel</button>
          </div>
        </div>
        <div className="hero-art"><Engine hot /></div>
      </section>
      <section id="soluciones" className="solutions">
        <h2>Una sola plataforma para toda la operación técnica</h2>
        <div className="grid3">
          {cards.map(([t, d, tag]) => (
            <article className="card" key={t}><h3>{t}</h3><p>{d}</p><span className="tag">{tag}</span></article>
          ))}
        </div>
      </section>
    </div>
  )
}

function Login({ onDone, onBack }) {
  const [f, setF] = useState({ username: '', password: '' })
  const [err, setErr] = useState('')
  const [busy, setBusy] = useState(false)
  const submit = async (e) => {
    e.preventDefault(); setBusy(true); setErr('')
    try { const r = await api('/auth/login', { method: 'POST', body: f }); setToken(r.accessToken); onDone(r.user) }
    catch (x) { setErr(x.status === 401 ? 'Usuario o contraseña incorrectos.' : x.message === 'Failed to fetch' ? 'No hay conexión con el servidor. Verifica que el backend esté en marcha.' : x.message) }
    finally { setBusy(false) }
  }
  return (
    <div className="login-wrap">
      <form className="login card" onSubmit={submit}>
        <Brand />
        <h2>Iniciar sesión</h2>
        <label>Usuario<input autoFocus value={f.username} onChange={(e) => setF({ ...f, username: e.target.value })} autoComplete="username" required /></label>
        <label>Contraseña<input type="password" value={f.password} onChange={(e) => setF({ ...f, password: e.target.value })} autoComplete="current-password" required /></label>
        {err && <div className="alert err" role="alert">{err}</div>}
        <button className="btn primary lg" disabled={busy}>{busy ? 'Entrando…' : 'Entrar'}</button>
        <button type="button" className="btn ghost" onClick={onBack}>Volver al inicio</button>
      </form>
    </div>
  )
}

export default function App() {
  const [user, setUser] = useState(null)
  const [view, setView] = useState('landing')
  const [boot, setBoot] = useState(hasToken())

  const logout = useCallback(async (silent) => {
    if (!silent) { try { await api('/auth/logout', { method: 'POST' }) } catch { /* token ya inválido */ } }
    setToken(''); setUser(null); setView('landing')
  }, [])

  useEffect(() => {
    setOnUnauthorized(() => logout(true))
    if (hasToken()) api('/auth/me').then(setUser).catch(() => setToken('')).finally(() => setBoot(false))
  }, [logout])

  if (boot) return <div className="center muted">Cargando…</div>
  if (user) return <Workspace user={user} onLogout={() => logout(false)} />
  if (view === 'login') return <Login onDone={setUser} onBack={() => setView('landing')} />
  return <Landing onLogin={() => setView('login')} />
}
