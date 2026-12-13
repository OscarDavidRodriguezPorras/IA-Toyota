const BASE = (import.meta.env.VITE_API_URL || 'http://localhost:8080') + '/api/v1'
export const session = { get token() { return sessionStorage.getItem('token') }, set token(v) { v ? sessionStorage.setItem('token', v) : sessionStorage.removeItem('token') } }

export async function api(path, { method = 'GET', body, headers = {}, blob } = {}) {
  const h = { ...headers }
  if (session.token) h.Authorization = `Bearer ${session.token}`
  if (body && !(body instanceof FormData)) { h['Content-Type'] = 'application/json'; body = JSON.stringify(body) }
  let res
  try { res = await fetch(BASE + path, { method, body, headers: h }) }
  catch { throw new Error('No hay conexión con el servidor. Verifica que el backend esté encendido.') }
  if (res.status === 401 && path !== '/auth/login') { session.token = null; location.reload() }
  if (!res.ok) {
    const e = await res.json().catch(() => ({}))
    throw new Error([e.message || `Error ${res.status}`, ...(e.details || [])].join(' · '))
  }
  if (blob) return res.blob()
  const text = await res.text()
  return text ? JSON.parse(text) : null
}
