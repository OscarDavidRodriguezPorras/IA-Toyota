import { useEffect, useState, useCallback } from 'react'
import { api } from './api'

export function useData(path) {
  const [state, set] = useState({ data: null, error: '' })
  const load = useCallback(() => path && api(path).then(data => set({ data, error: '' }), e => set({ data: null, error: e.message })), [path])
  useEffect(() => { set({ data: null, error: '' }); load() }, [load])
  return { ...state, load }
}
export const date = v => v ? new Date(v).toLocaleString('es-CO', { dateStyle: 'short', timeStyle: 'short' }) : '—'
export const nice = v => v ? v.replaceAll('_', ' ').toLowerCase().replace(/^./, c => c.toUpperCase()) : '—'
export const opts = list => (list || []).map(x => ({ value: x.id, label: `${x.code} · ${x.name}` }))
export const Error_ = ({ msg }) => msg ? <p className="error" role="alert">{msg}</p> : null

/* Formulario genérico: fields = [{n, label, type, options, optional, min, max}] */
export function Form({ fields, submit, onSubmit, initial = {}, onChange }) {
  const [v, setV] = useState(initial), [error, setError] = useState(''), [busy, setBusy] = useState(false)
  const set = (n, value) => { const next = { ...v, [n]: value }; setV(next); onChange?.(next) }
  const send = async e => {
    e.preventDefault(); setBusy(true); setError('')
    const body = Object.fromEntries(Object.entries(v).filter(([, x]) => x !== ''))
    try { await onSubmit(body); setV(initial) } catch (err) { setError(err.message) }
    setBusy(false)
  }
  return <form onSubmit={send}>
    {fields.map(f => {
      const p = { required: !f.optional, value: v[f.n] ?? (f.type === 'multi' ? [] : ''), onChange: e => set(f.n, e.target.value), minLength: f.min, maxLength: f.max }
      return <label key={f.n}>{f.label}
        {f.type === 'area' ? <textarea rows="3" {...p} />
          : f.type === 'select' || f.type === 'multi' ? <select {...p} multiple={f.type === 'multi'}
              onChange={e => set(f.n, f.type === 'multi' ? [...e.target.selectedOptions].map(o => o.value) : e.target.value)}>
              {f.type === 'select' && <option value="">Selecciona…</option>}
              {f.options.map(o => <option key={o.value ?? o} value={o.value ?? o}>{o.label ?? nice(o)}</option>)}
            </select>
          : <input type={f.type || 'text'} {...p} />}
      </label>
    })}
    <Error_ msg={error} />
    <button className="primary" disabled={busy}>{busy ? 'Enviando…' : submit}</button>
  </form>
}

/* Barra de filtros: devuelve los parámetros listos para la URL */
export function Filters({ fields, onApply }) {
  const [v, setV] = useState({})
  const set = (n, x) => {
    const next = { ...v, [n]: x }; setV(next)
    const p = new URLSearchParams()
    fields.forEach(f => next[f.n] && p.set(f.n, f.type === 'datetime-local' ? new Date(next[f.n]).toISOString() : next[f.n]))
    onApply(p.toString())
  }
  return <div className="filters">{fields.map(f => <label key={f.n}>{f.label}
    {f.options ? <select value={v[f.n] || ''} onChange={e => set(f.n, e.target.value)}><option value="">Todos</option>
        {f.options.map(o => <option key={o.value ?? o} value={o.value ?? o}>{o.label ?? nice(o)}</option>)}</select>
      : <input type={f.type || 'text'} value={v[f.n] || ''} onChange={e => set(f.n, e.target.value)} />}
  </label>)}</div>
}
