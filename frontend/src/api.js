const TOKEN = 'token'

export function token() {
  return localStorage.getItem(TOKEN)
}

export function setSession(data) {
  localStorage.setItem(TOKEN, data.token)
  localStorage.setItem('user', JSON.stringify(data.user || data.admin || {}))
}

export function clearSession() {
  localStorage.removeItem(TOKEN)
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
