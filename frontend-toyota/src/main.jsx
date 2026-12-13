import { createRoot } from 'react-dom/client'
import { useEffect, useState } from 'react'
import { api, session } from './api'
import { Form, nice, useData } from './ui'
import Cases from './cases'
import { Documents, Audit, Admin } from './admin'
import './styles.css'

const Brand = () => <div className="brand"><i /><div><b>AUTO-IA <em>PRO</em></b><small>Diagnóstico y asistencia técnica industrial</small></div></div>

function Landing({ onLogin }) {
  const health = useData('/health')
  return <div className="landing"><header><Brand /></header>
    <div className="hero"><div>
      <h1>Diagnóstico técnico claro, trazable y seguro</h1>
      <p>Registra fallas de tus equipos, adjunta evidencias, escala a un especialista y consulta los documentos vigentes de tu planta.</p>
      <ul><li>Acceso por rol, planta y activo</li><li>Auditoría de cada operación</li><li>Recordatorio LOTO en cada caso</li></ul>
    </div>
    <section className="panel"><h2>Iniciar sesión</h2><small>{health.error || (health.data ? 'Servidor conectado' : 'Comprobando servidor…')}</small>
      <Form submit="Entrar" fields={[{ n: 'username', label: 'Usuario' }, { n: 'password', label: 'Contraseña', type: 'password' }]}
        onSubmit={async b => { const r = await api('/auth/login', { method: 'POST', body: b }); session.token = r.accessToken; onLogin(r.user) }} />
    </section></div></div>
}

function Shell({ me, logout }) {
  const has = (...r) => r.some(x => me.roles.includes(x))
  const views = [
    has('TECNICO_MANTENIMIENTO', 'ESPECIALISTA_TECNICO', 'SUPERVISOR_PLANTA') && ['cases', 'Diagnóstico'],
    me.roles.some(r => r !== 'ADMINISTRADOR_PLATAFORMA') && ['docs', 'Manuales'],
    has('ADMINISTRADOR_PLATAFORMA') && ['admin', 'Administración'],
    has('AUDITOR_SEGURIDAD') && ['audit', 'Auditoría']].filter(Boolean)
  const [view, setView] = useState(views[0]?.[0]), [q, setQ] = useState('')
  const [cat, setCat] = useState({ plants: [], lines: [], assets: [] })
  const load = () => Promise.all(['/plants', '/production-lines', '/assets'].map(p => api(p + '?size=100').then(r => r.content, () => [])))
    .then(([plants, lines, assets]) => setCat({ plants, lines, assets }))
  useEffect(() => { load() }, [])
  const props = { me, q, cat: { ...cat, load } }
  return <><header><Brand />
    <nav>{views.map(([k, l]) => <button key={k} className={k === view ? 'on' : ''} onClick={() => { setView(k); setQ('') }}>{l}</button>)}</nav>
    {(view === 'cases' || view === 'docs') && <input className="search" type="search" aria-label="Buscar" placeholder="Buscar…" value={q} onChange={e => setQ(e.target.value)} />}
    <div className="user"><span>{me.fullName}<small>{[...me.roles].map(nice).join(', ')}</small></span><button onClick={logout}>Salir</button></div></header>
    {view === 'cases' && <Cases {...props} />}{view === 'docs' && <Documents {...props} />}{view === 'admin' && <Admin {...props} />}{view === 'audit' && <Audit />}
  </>
}

function App() {
  const [me, setMe] = useState(null), [loading, setLoading] = useState(!!session.token)
  useEffect(() => { if (session.token) api('/auth/me').then(setMe, () => {}).finally(() => setLoading(false)) }, [])
  const logout = async () => { await api('/auth/logout', { method: 'POST' }).catch(() => {}); session.token = null; setMe(null) }
  if (loading) return <p>Cargando…</p>
  return me ? <Shell me={me} logout={logout} /> : <Landing onLogin={setMe} />
}
createRoot(document.getElementById('root')).render(<App />)
