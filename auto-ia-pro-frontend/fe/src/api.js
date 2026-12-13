const BASE = import.meta.env.VITE_API_URL || '/api/v1'
let token = sessionStorage.getItem('tk') || ''
let onUnauthorized = () => {}

export const setToken = (t) => { token = t || ''; t ? sessionStorage.setItem('tk', t) : sessionStorage.removeItem('tk') }
export const hasToken = () => !!token
export const setOnUnauthorized = (fn) => { onUnauthorized = fn }

export async function api(path, { method = 'GET', body, form, headers = {}, raw } = {}) {
  const h = { ...headers }
  if (token) h.Authorization = `Bearer ${token}`
  let payload
  if (form) payload = form
  else if (body !== undefined) { h['Content-Type'] = 'application/json'; payload = JSON.stringify(body) }
  const res = await fetch(BASE + path, { method, headers: h, body: payload })
  if (res.status === 401 && token && !path.startsWith('/auth/login')) onUnauthorized()
  if (!res.ok) {
    let err = {}
    try { err = await res.json() } catch { /* sin cuerpo */ }
    const e = new Error(err.details?.length ? err.details.join(' · ') : err.message || `Error ${res.status}`)
    e.status = res.status
    throw e
  }
  if (raw) return res
  const text = await res.text()
  return text ? JSON.parse(text) : null
}

export const qs = (o) => {
  const p = new URLSearchParams()
  Object.entries(o).forEach(([k, v]) => v !== undefined && v !== '' && v !== null && p.set(k, v))
  const s = p.toString()
  return s ? `?${s}` : ''
}
