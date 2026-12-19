const TOKEN = 'token'

export function token() {
  return localStorage.getItem(TOKEN) || sessionStorage.getItem(TOKEN)
}

export function setSession(data, remember = true) {
  localStorage.removeItem(TOKEN)
  sessionStorage.removeItem(TOKEN)
  ;(remember ? localStorage : sessionStorage).setItem(TOKEN, data.token)
  const person = { ...(data.user || data.admin || {}) }
  person.platform_admin = !data.user && !!data.admin
  localStorage.setItem('user', JSON.stringify(person))
}

export function clearSession() {
  localStorage.removeItem(TOKEN)
  sessionStorage.removeItem(TOKEN)
  localStorage.removeItem('user')
}

export function currentUser() {
  try { return JSON.parse(localStorage.getItem('user') || '{}') } catch { return {} }
}

export async function api(path, options = {}) {
  const headers = { 'X-Client': 'pc', ...(options.headers || {}) }
  if (!(options.body instanceof FormData)) headers['Content-Type'] = 'application/json'
  if (token()) headers.Authorization = 'Bearer ' + token()
  const res = await fetch(path, { ...options, headers })
  const type = res.headers.get('content-type') || ''
  if (type.includes('application/json')) {
    const body = await res.json()
    if (!res.ok) throw new Error(body.error?.message || '请求失败')
    return body
  }
  if (!res.ok) throw new Error('请求失败')
  return res
}

export async function download(path, filename) {
  const res = await api(path)
  const blob = await res.blob()
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = filename
  a.click()
  URL.revokeObjectURL(url)
}
