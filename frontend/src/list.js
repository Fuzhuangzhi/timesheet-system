import { api } from './api'

export async function rows(path) {
  const join = path.includes('?') ? '&' : '?'
  const body = await api(path + join + 'page_size=100')
  return body.data || []
}

export function includesText(value, keyword) {
  if (!keyword) return true
  return String(value ?? '').toLowerCase().includes(String(keyword).toLowerCase())
}

export function inRange(value, start, end) {
  if (!value) return !start && !end
  const text = String(value).slice(0, 10)
  if (start && text < start) return false
  if (end && text > end) return false
  return true
}
