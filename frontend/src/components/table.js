export const STATUS = {
  draft: '草稿', pending: '审批中', approved: '已通过', rejected: '已驳回',
  active: '启用', disabled: '停用', closed: '已关闭'
}

export const AUDIT_COLUMNS = [
  { key: 'created_by_name', label: '创建人' },
  { key: 'created_at', label: '创建时间', time: true },
  { key: 'updated_by_name', label: '更新人' },
  { key: 'updated_at', label: '更新时间', time: true }
]

export function fmt(value) {
  if (value == null || value === '') return ''
  if (typeof value === 'string' && /^\d{4}-\d{2}-\d{2}T/.test(value)) {
    const hasZone = /(Z|[+-]\d{2}:?\d{2})$/.test(value)
    const d = new Date(hasZone ? value : value + 'Z')
    if (!Number.isNaN(d.getTime())) {
      const parts = new Intl.DateTimeFormat('zh-CN', { timeZone: 'Asia/Shanghai', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit', hour12: false }).formatToParts(d)
      const g = t => parts.find(x => x.type === t)?.value || ''
      const hour = g('hour') === '24' ? '00' : g('hour')
      return `${g('year')}-${g('month')}-${g('day')} ${hour}:${g('minute')}:${g('second')}`
    }
    return value.replace('T', ' ').slice(0, 19)
  }
  return value
}

export function statusText(value) {
  return STATUS[value] || value || ''
}

export async function loadAll(api, path) {
  const sep = path.includes('?') ? '&' : '?'
  const rows = []
  let page = 1
  while (true) {
    const body = await api(path + sep + 'page=' + page + '&page_size=100')
    if (!body.meta) return Array.isArray(body.data) ? body.data : []
    rows.push(...body.data)
    if (rows.length >= body.meta.total || body.data.length === 0) return rows
    page++
  }
}

export function matchText(value, keyword) {
  if (!keyword) return true
  return String(value ?? '').toLowerCase().includes(String(keyword).toLowerCase())
}

export function inRange(value, from, to) {
  const v = String(value ?? '').slice(0, 10)
  if (from && (!v || v < from)) return false
  if (to && (!v || v > to)) return false
  return true
}
