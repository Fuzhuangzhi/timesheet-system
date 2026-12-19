export function currentUser() {
  try { return JSON.parse(localStorage.getItem('user') || '{}') } catch { return {} }
}

export function isPlatform() {
  const user = currentUser()
  return Boolean(user.login_name && !user.menus && !user.tenant_id)
}

export function menusOf(user = currentUser()) {
  return new Set(user.menus || [])
}

export const NAV = [
  { group: '工作', items: [
    { path: '/todos', label: '我的待办', menu: 'todos' },
    { path: '/timesheets/day', label: '工时申报', menu: 'timesheets' },
    { path: '/my-timesheets', label: '我的申报', menu: 'my-timesheets' },
    { path: '/approvals', label: '审批中心', menu: 'approvals' }
  ]},
  { group: '数据', items: [
    { path: '/statistics', label: '工时统计', menu: 'statistics' },
    { path: '/reports', label: '报表中心', menu: 'reports' },
    { path: '/dashboards', label: '可视化大屏', menu: 'dashboards' }
  ]},
  { group: '管理', items: [
    { path: '/users', label: '用户管理', menu: 'users' },
    { path: '/projects', label: '项目管理', menu: 'projects' },
    { path: '/roles', label: '角色管理', menu: 'roles' },
    { path: '/flows', label: '审批流程配置', menu: 'flows' },
    { path: '/notifications', label: '通知设置', menu: 'notifications' }
  ]},
  { group: '运维', items: [
    { path: '/audit-logs', label: '操作记录', menu: 'audit-logs' },
    { path: '/usage', label: '使用统计', menu: 'usage' },
    { path: '/error-logs', label: '接口错误日志', menu: 'error-logs' },
    { path: '/monitor', label: '系统监控', menu: 'monitor' },
    { path: '/storage', label: '文件存储', menu: 'storage' }
  ]}
]

export function visibleNav(user = currentUser()) {
  const menus = menusOf(user)
  return NAV.map(group => ({
    ...group,
    items: group.items.filter(item => menus.has(item.menu))
  })).filter(group => group.items.length)
}

export function statusTag(status) {
  if (['approved', 'active', 'success'].includes(status)) return 'green'
  if (['pending', 'draft', 'simulated'].includes(status)) return 'yellow'
  if (['rejected', 'failed', 'disabled', 'closed'].includes(status)) return 'red'
  return 'gray'
}

export function formatTime(value) {
  if (!value) return ''
  const text = String(value).replace('T', ' ')
  return text.length >= 16 ? text.slice(0, 16) : text
}

export function statusText(status) {
  return ({
    draft: '草稿', pending: '审批中', approved: '已通过', rejected: '已驳回',
    active: '进行中', closed: '已关闭', disabled: '已停用', success: '成功',
    simulated: '本地模拟', failed: '失败'
  })[status] || status
}
