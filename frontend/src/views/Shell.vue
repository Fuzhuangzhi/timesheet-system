<template>
  <div class="layout app-layout">
    <aside class="side nav">
      <div class="brand"><span class="logo">时</span><span>工时管理</span></div>
      <template v-for="g in groups" :key="g.name">
        <div v-if="g.items.length" class="group">{{ g.name }}</div>
        <button v-for="m in g.items" :key="m.key" :class="{ active: page === m.key }" @click="go(m.key)">{{ m.label }}</button>
      </template>
    </aside>
    <div class="content">
      <header class="topbar">
        <h2>{{ title }}</h2>
        <div class="top-right">
          <button v-if="!platform" class="bell" @click="showMessages = !showMessages">消息<span v-if="unread" class="badge">{{ unread }}</span></button>
          <span v-if="roleNames" class="muted">{{ roleNames }}</span>
          <div class="user-menu">
            <button @click="menuOpen = !menuOpen">{{ user.nickname || user.name || user.login_name || '平台管理员' }} {{ menuOpen ? '▴' : '▾' }}</button>
            <div v-if="menuOpen" class="dropdown">
              <button v-if="!platform" @click="go('password')">修改密码</button>
              <button @click="logout">退出登录</button>
            </div>
          </div>
        </div>
      </header>
      <div v-if="showMessages" class="msg-panel card">
        <div class="row between"><strong>消息</strong><button @click="showMessages = false">关闭</button></div>
        <div v-for="m in messages" :key="m.id" class="msg" @click="read(m)">
          <strong>{{ m.title }}</strong><span>{{ m.content }}</span><small class="muted">{{ fmt(m.created_at) }} {{ m.read_at ? '已读' : '未读' }}</small>
        </div>
        <p v-if="!messages.length" class="muted">暂无消息</p>
      </div>
      <main class="main">
        <p v-if="mustChange" class="error">首次登录需要先修改初始密码。</p>
        <component :is="current" v-if="current" />
      </main>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api, clearSession, currentUser } from '../api'
import { fmt } from '../components/table'
import Todos from './Todos.vue'
import MyTimesheets from './MyTimesheets.vue'
import Timesheets from './Timesheets.vue'
import Approvals from './Approvals.vue'
import Statistics from './Statistics.vue'
import Projects from './Projects.vue'
import Users from './Users.vue'
import Roles from './Roles.vue'
import Flows from './Flows.vue'
import Reports from './Reports.vue'
import Dashboards from './Dashboards.vue'
import Notifications from './Notifications.vue'
import AuditLogs from './AuditLogs.vue'
import Usage from './Usage.vue'
import ErrorLogs from './ErrorLogs.vue'
import Monitor from './Monitor.vue'
import Storage from './Storage.vue'
import Password from './Password.vue'
import Platform from './Platform.vue'

const router = useRouter()
const user = currentUser()
const platform = user.platform_admin === true
const mustChange = !!user.must_change_password
const ALL = [
  { key: 'todos', label: '我的待办', group: '工作', comp: Todos },
  { key: 'my-timesheets', label: '工时申报', group: '工作', comp: MyTimesheets },
  { key: 'timesheets', label: '我的申报', group: '工作', comp: Timesheets },
  { key: 'approvals', label: '审批中心', group: '工作', comp: Approvals },
  { key: 'statistics', label: '工时统计', group: '数据', comp: Statistics },
  { key: 'reports', label: '报表中心', group: '数据', comp: Reports },
  { key: 'dashboards', label: '可视化大屏', group: '数据', comp: Dashboards },
  { key: 'users', label: '用户管理', group: '管理', comp: Users },
  { key: 'projects', label: '项目管理', group: '管理', comp: Projects },
  { key: 'roles', label: '角色管理', group: '管理', comp: Roles },
  { key: 'flows', label: '审批流程配置', group: '管理', comp: Flows },
  { key: 'notifications', label: '通知设置', group: '管理', comp: Notifications },
  { key: 'audit-logs', label: '操作记录', group: '运维', comp: AuditLogs },
  { key: 'usage', label: '使用统计', group: '运维', comp: Usage },
  { key: 'error-logs', label: '接口错误日志', group: '运维', comp: ErrorLogs },
  { key: 'monitor', label: '系统监控', group: '运维', comp: Monitor },
  { key: 'storage', label: '文件存储', group: '运维', comp: Storage },
  { key: 'password', label: '修改密码', group: '', comp: Password }
]
const allowed = Array.isArray(user.menus) ? user.menus : []
const perms = user.permissions || []
function visible(m) {
  if (m.key === 'password') return false
  if (allowed.includes(m.key)) return true
  if (m.key === 'my-timesheets') return allowed.includes('timesheets') || perms.includes('timesheet.fill')
  if (m.key === 'users') return perms.includes('user.manage') || perms.includes('department.manage')
  return false
}
const items = platform ? [{ key: 'platform', label: '租户管理', group: '平台', comp: Platform }] : ALL.filter(visible)
const groups = computed(() => ['工作', '数据', '管理', '运维', '平台'].map(name => ({ name, items: items.filter(m => m.group === name) })))
const page = ref(mustChange && !platform ? 'password' : (items.find(m => m.key === 'todos')?.key || items[0]?.key || 'password'))
const current = computed(() => (ALL.concat(items)).find(m => m.key === page.value)?.comp)
const title = computed(() => page.value === 'password' ? '修改密码' : (items.find(m => m.key === page.value)?.label || ''))
const roleNames = computed(() => (user.roles || []).map(r => r.name || r).join('、'))
const menuOpen = ref(false)
const showMessages = ref(false)
const messages = ref([])
const unread = computed(() => messages.value.filter(m => !m.read_at).length)
function go(key) { page.value = key; menuOpen.value = false }
function onPageRequest(e) { if (e.detail) go(e.detail) }
window.addEventListener('timesheet-page', onPageRequest)
async function loadMessages() {
  if (platform) return
  try { messages.value = (await api('/api/v1/notifications')).data || [] } catch {}
}
async function read(m) {
  if (m.read_at) return
  try { await api('/api/v1/notifications/' + m.id + '/read', { method: 'POST' }); await loadMessages() } catch {}
}
async function logout() {
  try { await api('/api/v1/auth/logout', { method: 'POST' }) } catch {}
  clearSession()
  router.push('/login')
}
onMounted(loadMessages)
</script>

<style scoped>
.app-layout { display: grid; grid-template-columns: 220px 1fr; min-height: 100vh; }
.nav { background: #0f2742; color: #cbd5e1; padding: 16px 12px; display: flex; flex-direction: column; gap: 2px; }
.brand { display: flex; align-items: center; gap: 8px; color: #fff; font-weight: 600; margin-bottom: 12px; }
.logo { background: #2f80ed; color: #fff; border-radius: 6px; width: 28px; height: 28px; display: grid; place-items: center; }
.group { font-size: 12px; color: #64748b; margin: 12px 8px 4px; }
.nav button { text-align: left; background: transparent; color: #cbd5e1; border: 0; padding: 8px 12px; border-radius: 6px; }
.nav button.active { background: #2f80ed; color: #fff; }
.content { display: flex; flex-direction: column; min-width: 0; }
.topbar { display: flex; justify-content: space-between; align-items: center; padding: 12px 24px; background: #fff; border-bottom: 1px solid #e2e8f0; }
.topbar h2 { margin: 0; font-size: 18px; }
.top-right { display: flex; align-items: center; gap: 16px; }
.bell { position: relative; }
.badge { background: #e5484d; color: #fff; border-radius: 999px; font-size: 11px; padding: 0 5px; margin-left: 4px; }
.user-menu { position: relative; }
.dropdown { position: absolute; right: 0; top: 110%; background: #fff; border: 1px solid #e2e8f0; border-radius: 8px; display: flex; flex-direction: column; min-width: 120px; z-index: 10; }
.dropdown button { border: 0; text-align: left; }
.msg-panel { position: absolute; right: 24px; top: 60px; width: 360px; z-index: 9; max-height: 70vh; overflow: auto; }
.msg { display: flex; flex-direction: column; padding: 8px 0; border-bottom: 1px solid #f1f5f9; cursor: pointer; }
.between { justify-content: space-between; }
</style>
