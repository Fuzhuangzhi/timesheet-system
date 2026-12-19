<template>
  <div class="layout">
    <aside>
      <h2>工时系统</h2>
      <p>{{ user.name || user.login_name || '平台管理员' }}</p>
      <button v-for="item in menus" :key="item.id" :class="{ active: page === item.id }" @click="page = item.id">{{ item.label }}</button>
      <button @click="logout">退出</button>
    </aside>
    <main>
      <p v-if="error" class="error">{{ error }}</p>
      <p v-if="notice" class="muted">{{ notice }}</p>

      <section v-if="page === 'projects'" class="panel">
        <h2>项目管理</h2>
        <div class="row">
          <input v-model="projectForm.name" placeholder="项目名称" />
          <input v-model="projectForm.manager" placeholder="负责人用户编号" />
          <input v-model="projectForm.start" placeholder="开始日期" />
          <input v-model="projectForm.end" placeholder="结束日期" />
          <button class="primary" @click="createProject">新建项目</button>
          <button @click="download('/api/v1/lists/projects/import-template', 'projects-template.xlsx')">下载模板</button>
          <input type="file" @change="importFile('projects', $event)" />
          <button v-if="importJob" @click="download('/api/v1/lists/projects/import/' + importJob + '/errors', 'import-errors.xlsx')">下载错误详情</button>
        </div>
        <table>
          <thead><tr><th>编号</th><th>名称</th><th>负责人</th><th>开始</th><th>结束</th><th>状态</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th></tr></thead>
          <tbody>
            <tr v-for="row in projects" :key="row.id">
              <td>{{ row.code }}</td><td>{{ row.name }}</td>
              <td>{{ (row.managers || []).map(m => m.display).join('、') }}</td>
              <td>{{ row.start_date }}</td><td>{{ row.end_date }}</td><td>{{ row.status }}</td>
              <td>{{ row.created_by_name }}</td><td>{{ row.created_at }}</td>
              <td>{{ row.updated_by_name }}</td><td>{{ row.updated_at }}</td>
            </tr>
          </tbody>
        </table>
      </section>

      <section v-else-if="page === 'timesheets'" class="panel">
        <h2>工时申报</h2>
        <div class="row">
          <select v-model="sheetForm.project_id">
            <option disabled value="">选择项目</option>
            <option v-for="p in selectable" :key="p.id" :value="p.id">{{ p.code }} {{ p.name }}</option>
          </select>
          <input v-model="sheetForm.work_date" type="date" />
          <input v-model="sheetForm.hours" placeholder="工时" />
          <input v-model="sheetForm.description" placeholder="工作内容" />
          <button class="primary" @click="saveSheet(false)">保存草稿</button>
          <button @click="saveSheet(true)">保存并提交</button>
        </div>
        <table>
          <thead><tr><th>日期</th><th>项目</th><th>工时</th><th>状态</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th><th></th></tr></thead>
          <tbody>
            <tr v-for="row in timesheets" :key="row.id">
              <td>{{ row.work_date }}</td><td>{{ row.project_code }} {{ row.project_name }}</td><td>{{ row.hours }}</td><td>{{ row.status }}</td>
              <td>{{ row.created_by_name }}</td><td>{{ row.created_at }}</td><td>{{ row.updated_by_name }}</td><td>{{ row.updated_at }}</td>
              <td><button v-if="row.status === 'draft' || row.status === 'rejected'" @click="submitSheet(row.id)">提交</button></td>
            </tr>
          </tbody>
        </table>
      </section>

      <section v-else-if="page === 'approvals'" class="panel">
        <h2>审批中心</h2>
        <table>
          <thead><tr><th>提交人</th><th>项目</th><th>日期</th><th>工时</th><th>超时</th><th></th></tr></thead>
          <tbody>
            <tr v-for="row in pending" :key="row.id">
              <td>{{ row.user_name }}</td><td>{{ row.project_name }}</td><td>{{ row.work_date }}</td><td>{{ row.hours }}</td><td>{{ row.is_overdue ? '是' : '否' }}</td>
              <td>
                <button @click="approve(row.id)">通过</button>
                <button @click="reject(row.id)">驳回</button>
              </td>
            </tr>
          </tbody>
        </table>
      </section>

      <section v-else-if="page === 'users'" class="panel">
        <h2>用户管理</h2>
        <table>
          <thead><tr><th>账号</th><th>姓名</th><th>昵称</th><th>状态</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th></tr></thead>
          <tbody>
            <tr v-for="row in users" :key="row.id">
              <td>{{ row.login_name }}</td><td>{{ row.name }}</td><td>{{ row.nickname }}</td><td>{{ row.status }}</td>
              <td>{{ row.created_by_name }}</td><td>{{ row.created_at }}</td><td>{{ row.updated_by_name }}</td><td>{{ row.updated_at }}</td>
            </tr>
          </tbody>
        </table>
      </section>

      <section v-else-if="page === 'dashboard'" class="panel">
        <h2>可视化大屏</h2>
        <div class="stats">
          <div class="stat" v-for="row in stats" :key="row.key"><div>{{ row.label }}</div><strong>{{ row.hours }} 小时</strong></div>
        </div>
      </section>

      <section v-else-if="page === 'audit'" class="panel">
        <h2>操作记录</h2>
        <p class="muted">操作记录只支持查询和导出，不能导入、批量修改或批量删除。</p>
        <button @click="download('/api/v1/audit-logs/export', 'audit-logs.csv')">导出</button>
        <table>
          <thead><tr><th>操作人</th><th>模块</th><th>动作</th><th>结果</th><th>时间</th></tr></thead>
          <tbody>
            <tr v-for="row in audits" :key="row.id">
              <td>{{ row.operator_name }}</td><td>{{ row.module }}</td><td>{{ row.action }}</td><td>{{ row.result }}</td><td>{{ row.created_at }}</td>
            </tr>
          </tbody>
        </table>
      </section>

      <section v-else-if="page === 'platform'" class="panel">
        <h2>平台租户</h2>
        <div class="row">
          <input v-model="tenantForm.code" placeholder="租户标识" />
          <input v-model="tenantForm.name" placeholder="租户名称" />
          <button class="primary" @click="createTenant">开通租户</button>
        </div>
        <table>
          <thead><tr><th>标识</th><th>名称</th><th>状态</th><th></th></tr></thead>
          <tbody>
            <tr v-for="row in tenants" :key="row.id">
              <td>{{ row.code }}</td><td>{{ row.name }}</td><td>{{ row.status }}</td>
              <td>
                <button @click="tenantStatus(row, 'disable')">停用</button>
                <button @click="tenantStatus(row, 'enable')">启用</button>
              </td>
            </tr>
          </tbody>
        </table>
      </section>

      <section v-else class="panel">
        <h2>待办</h2>
        <ul><li v-for="row in todos" :key="row.id">{{ row.type }} · {{ row.timesheet?.project_name }} · {{ row.timesheet?.work_date }}</li></ul>
      </section>
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { api, clearSession, currentUser, download } from '../api'

const router = useRouter()
const user = ref(currentUser())
const page = ref('todos')
const error = ref('')
const notice = ref('')
const projects = ref([])
const timesheets = ref([])
const selectable = ref([])
const pending = ref([])
const users = ref([])
const stats = ref([])
const audits = ref([])
const todos = ref([])
const tenants = ref([])
const importJob = ref(null)
const projectForm = reactive({ name: '', manager: '', start: '2026-03-01', end: '2026-06-30' })
const sheetForm = reactive({ project_id: '', work_date: '2026-03-03', hours: '2', description: '' })
const tenantForm = reactive({ code: '', name: '' })

const menus = computed(() => {
  if (user.value.login_name === undefined && localStorage.getItem('token')) {
    return [{ id: 'platform', label: '平台租户' }]
  }
  const allowed = new Set(user.value.menus || [])
  const all = [
    { id: 'todos', label: '我的待办', menu: 'todos' },
    { id: 'timesheets', label: '工时申报', menu: 'my-timesheets' },
    { id: 'approvals', label: '审批中心', menu: 'approvals' },
    { id: 'projects', label: '项目管理', menu: 'projects' },
    { id: 'users', label: '用户管理', menu: 'users' },
    { id: 'dashboard', label: '可视化大屏', menu: 'dashboards' },
    { id: 'audit', label: '操作记录', menu: 'audit-logs' }
  ]
  return all.filter(item => allowed.has(item.menu) || (user.value.permissions || []).includes('user.manage'))
})

async function load() {
  error.value = ''
  try {
    if (page.value === 'platform') tenants.value = (await api('/api/v1/platform/tenants')).data
    if (page.value === 'projects') projects.value = (await api('/api/v1/projects')).data
    if (page.value === 'timesheets') {
      timesheets.value = (await api('/api/v1/timesheets')).data
      selectable.value = (await api('/api/v1/timesheets/selectable-projects')).data
    }
    if (page.value === 'approvals') pending.value = (await api('/api/v1/approvals/pending')).data
    if (page.value === 'users') users.value = (await api('/api/v1/admin/users')).data
    if (page.value === 'dashboard') stats.value = (await api('/api/v1/statistics/by-project')).data
    if (page.value === 'audit') audits.value = (await api('/api/v1/audit-logs')).data
    if (page.value === 'todos') todos.value = (await api('/api/v1/todos')).data
  } catch (e) {
    error.value = e.message
  }
}

async function createProject() {
  const manager = Number(projectForm.manager || user.value.id)
  await api('/api/v1/projects', { method: 'POST', body: JSON.stringify({
    name: projectForm.name, department_id: user.value.department_id, manager_ids: [manager], member_ids: [manager],
    start_date: projectForm.start, end_date: projectForm.end
  }) })
  notice.value = '项目已创建，编号由系统生成'
  await load()
}

async function saveSheet(submit) {
  await api('/api/v1/timesheets', { method: 'POST', body: JSON.stringify({ ...sheetForm, hours: Number(sheetForm.hours), submit }) })
  await load()
}

async function submitSheet(id) {
  await api('/api/v1/timesheets/' + id + '/submit', { method: 'POST' })
  await load()
}

async function approve(id) {
  await api('/api/v1/approvals/' + id + '/approve', { method: 'POST', body: JSON.stringify({ comment: '同意' }) })
  await load()
}

async function reject(id) {
  const reason = prompt('请填写驳回原因')
  if (!reason) return
  await api('/api/v1/approvals/' + id + '/reject', { method: 'POST', body: JSON.stringify({ reason }) })
  await load()
}

async function importFile(list, event) {
  const file = event.target.files[0]
  if (!file) return
  const data = new FormData()
  data.append('file', file)
  const body = await api('/api/v1/lists/' + list + '/import', { method: 'POST', body: data })
  notice.value = body.data.message
  importJob.value = body.data.has_errors ? body.data.job_id : null
  await load()
}

async function createTenant() {
  await api('/api/v1/platform/tenants', { method: 'POST', body: JSON.stringify(tenantForm) })
  await load()
}

async function tenantStatus(row, action) {
  await api('/api/v1/platform/tenants/' + row.id + '/' + action, { method: 'POST' })
  await load()
}

async function logout() {
  try { await api('/api/v1/auth/logout', { method: 'POST' }) } catch {}
  clearSession()
  router.push('/login')
}

watch(page, load)
onMounted(async () => {
  if (!user.value.menus && localStorage.getItem('token')) {
    try { user.value = (await api('/api/v1/auth/me')).data } catch { page.value = 'platform' }
  }
  if (menus.value.length) page.value = menus.value[0].id
  await load()
})
</script>
