<template>
  <h2>工时申报</h2>
  <div class="tabs">
    <button :class="{ active: mode === 'day' }" @click="mode = 'day'">按天填报</button>
    <button :class="{ active: mode === 'week' }" @click="mode = 'week'; buildWeek()">按周填报</button>
  </div>
  <div v-if="mode === 'day'" class="entry-layout">
  <section class="card">
    <h3>{{ form.id ? '编辑草稿' : '新建工时申报' }}</h3>
    <p class="muted">提交后进入审批流程，审批通过后可以撤回。</p>
    <div class="row">
      <div class="field" v-if="proxyUsers.length"><label>申报人</label>
        <select v-model="form.user_id" @change="loadProjects"><option value="">本人</option><option v-for="u in proxyUsers" :key="u.id" :value="u.id">{{ u.display }}</option></select>
      </div>
      <div class="field"><label>工作日期 *</label><input type="date" v-model="form.work_date" /></div>
      <div class="field"><label>工时（小时）*</label><input type="number" step="0.5" min="0.5" max="24" v-model="form.hours" /></div>
      <div class="field"><label>关联项目 *</label>
        <select v-model="form.project_id"><option value="">请选择</option><option v-for="p in projects" :key="p.id" :value="p.id">{{ p.code }} {{ p.name }}</option></select>
      </div>
    </div>
    <div class="field"><label>工作内容</label><textarea v-model="form.description" rows="3"></textarea></div>
    <div class="field" v-if="form.id">
      <label>附件（单个不超过 {{ limits.max_size_mb }}MB，每条最多 {{ limits.max_count }} 个）</label>
      <input type="file" @change="upload" />
      <div v-for="a in attachments" :key="a.id" class="row">
        <span>{{ a.file_name || a.name }}</span>
        <button @click="download('/api/v1/attachments/' + a.id + '/download', a.file_name || a.name)">下载</button>
        <button @click="removeAttachment(a.id)">删除</button>
      </div>
    </div>
    <p v-else class="muted">保存草稿后可上传附件。</p>
    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="notice" class="muted">{{ notice }}</p>
    <div class="row">
      <button @click="save(false)">保存草稿</button>
      <button class="primary" @click="save(true)">提交审批</button>
      <button v-if="form.id" @click="reset">取消编辑</button>
    </div>
  </section>
  <aside class="entry-side">
    <div class="card">
      <h3>审批流程</h3>
      <p class="muted">{{ flowName || '按当前项目匹配审批流程' }}</p>
      <ol class="flow-steps">
        <li v-for="(n, i) in flowNodes" :key="n.id || i">{{ n.name || n.id }}</li>
      </ol>
      <p v-if="!flowNodes.length" class="muted">选择项目后显示将经过的审批节点。</p>
    </div>
    <div class="card">
      <h3>本日已申报</h3>
      <div v-for="r in dayRows" :key="r.id" class="row">
        <span>{{ r.project_name }}</span><span>{{ r.hours }} 小时</span><span>{{ statusText(r.status) }}</span>
      </div>
      <p v-if="!dayRows.length" class="muted">这一天还没有申报。</p>
      <p>本日合计 {{ dayTotal }} 小时。单条和当天累计都不能超过 24 小时。</p>
    </div>
    <div class="card">
      <h3>提交后的通知</h3>
      <p class="muted">审批人按流程收到站内消息。企业微信、邮件等渠道由管理员在通知设置中启用。</p>
    </div>
  </aside>
  </div>
  <section v-else class="card">
    <ListTools list-key="timesheets" :selected="selected" :batch-fields="batchFields" @changed="load" />
    <div class="row">
      <button @click="shiftWeek(-7)">上一周</button>
      <span>{{ weekStart }} 至 {{ addDays(weekStart, 6) }}</span>
      <button @click="shiftWeek(7)">下一周</button>
      <button @click="weekRows.push(newRow(weekStart))">添加一行</button>
    </div>
    <table>
      <thead><tr><th>日期</th><th>项目</th><th>工时</th><th>工作内容</th><th>附件</th><th>状态</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th><th></th></tr></thead>
      <tbody>
        <template v-for="(r, i) in weekRows" :key="i">
          <tr>
            <td><input type="date" v-model="r.work_date" :disabled="!r.editable" :min="weekStart" :max="addDays(weekStart, 6)" /></td>
            <td><select v-model="r.project_id" :disabled="!r.editable"><option value="">请选择</option><option v-for="p in projects" :key="p.id" :value="p.id">{{ p.code }} {{ p.name }}</option></select></td>
            <td><input type="number" step="0.5" v-model="r.hours" :disabled="!r.editable" style="width:80px" /></td>
            <td><input v-model="r.description" :disabled="!r.editable" /></td>
            <td><label v-if="r.id && r.editable" class="filebtn">上传<input type="file" hidden @change="uploadWeek(r, $event)" /></label><span v-else-if="!r.id" class="muted">保存后可上传</span></td>
            <td>{{ r.id ? statusText(r.status) : '未保存' }}</td>
            <td>{{ r.created_by_name || '' }}</td><td>{{ fmt(r.created_at) }}</td><td>{{ r.updated_by_name || '' }}</td><td>{{ fmt(r.updated_at) }}</td>
            <td><button v-if="r.editable" @click="removeWeekRow(r, i)">删除</button></td>
          </tr>
          <tr v-if="r.error"><td colspan="11" class="error">{{ r.error }}</td></tr>
        </template>
      </tbody>
    </table>
    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="notice" class="muted">{{ notice }}</p>
    <div class="row">
      <button @click="saveWeek(false)">保存草稿</button>
      <button class="primary" @click="saveWeek(true)">提交本周</button>
    </div>
  </section>

  <div v-if="change" class="dialog-mask" @click.self="change = null">
    <div class="card">
      <h3>申请修改已通过的工时</h3>
      <p class="muted">{{ change.row.work_date }} {{ change.row.project_name }}，这条记录会重新走审批流程。</p>
      <div class="compare">
        <div>
          <h4>原内容</h4>
          <p>工作日期：{{ change.row.work_date }}</p>
          <p>项目：{{ change.row.project_name }}</p>
          <p>工时：{{ change.row.hours }}</p>
          <p>工作内容：{{ change.row.description }}</p>
        </div>
        <div>
          <h4>修改后</h4>
          <div class="field"><label>工时（小时）</label><input type="number" step="0.5" v-model="change.hours" /></div>
          <div class="field"><label>工作内容</label><textarea v-model="change.description"></textarea></div>
        </div>
      </div>
      <div class="field"><label>修改原因 *</label><textarea v-model="change.reason"></textarea></div>
      <p v-if="changeError" class="error">{{ changeError }}</p>
      <div class="row"><button class="primary" @click="submitChange">提交申请</button><button @click="change = null">取消</button></div>
    </div>
  </div>
  <div v-if="detail" class="drawer">
    <button @click="detail = null">关闭</button>
    <h3>工时详情</h3>
    <p>{{ detail.work_date }} {{ detail.project_name }} {{ detail.hours }} 小时，{{ statusText(detail.status) }}</p>
    <p>{{ detail.description }}</p>
    <h4>审批记录</h4>
    <div v-for="(r, i) in detail.records || []" :key="i">{{ fmt(r.created_at) }} {{ r.action }} {{ r.comment }}</div>
    <h4>附件</h4>
    <div v-for="a in detail.attachments || []" :key="a.id">{{ a.file_name || a.name }}</div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { api, currentUser, download } from '../api'
import DataTable from '../components/DataTable.vue'
import ListTools from '../components/ListTools.vue'
import { AUDIT_COLUMNS, STATUS, fmt, inRange, loadAll, matchText, statusText } from '../components/table'

const me = currentUser()
const mode = ref('day')
const projects = ref([])
const proxyUsers = ref([])
const limits = ref({ max_size_mb: 20, max_count: 5 })
const rows = ref([])
const attachments = ref([])
const error = ref('')
const notice = ref('')
const detail = ref(null)
const change = ref(null)
const changeError = ref('')
const today = new Date().toISOString().slice(0, 10)
const form = reactive({ id: null, user_id: '', work_date: today, hours: 8, project_id: '', description: '' })
const filter = reactive({ status: '', from: '', to: '', keyword: '' })
const weekStart = ref(monday(today))
const weekRows = ref([])

const columns = [
  { key: 'work_date', label: '工作日期' },
  { key: 'project_code', label: '项目编号' },
  { key: 'project_name', label: '项目' },
  { key: 'hours', label: '工时' },
  { key: 'description', label: '工作内容' },
  { key: 'status', label: '状态', status: true },
  { key: 'is_overdue', label: '超时', get: r => r.is_overdue ? '已超时' : '' },
  ...AUDIT_COLUMNS
]
const selected = ref([])
const batchFields = [
  { key: 'hours', label: '工时' },
  { key: 'description', label: '工作内容' },
  { key: 'work_date', label: '工作日期' }
]
const flowNodes = ref([])
const flowName = ref('')
const dayRows = computed(() => rows.value.filter(r => r.work_date === form.work_date && r.status !== 'rejected'))
const dayTotal = computed(() => dayRows.value.reduce((n, r) => n + Number(r.hours || 0), 0).toFixed(1))
async function loadFlow() {
  try {
    const q = form.project_id ? '?project_id=' + form.project_id : ''
    const data = (await api('/api/v1/timesheets/approval-preview' + q)).data || {}
    flowName.value = data.name || ''
    const nodes = (data.definition && data.definition.nodes) || []
    flowNodes.value = nodes.filter(n => n.type !== 'start')
  } catch { flowNodes.value = [] }
}
const filtered = computed(() => rows.value.filter(r =>
  (!filter.status || r.status === filter.status) && inRange(r.work_date, filter.from, filter.to) &&
  (matchText(r.project_name, filter.keyword) || matchText(r.description, filter.keyword))))

function monday(d) {
  const x = new Date(d + 'T00:00:00')
  const day = (x.getDay() + 6) % 7
  x.setDate(x.getDate() - day)
  return x.toISOString().slice(0, 10)
}
function addDays(d, n) {
  const x = new Date(d + 'T00:00:00')
  x.setDate(x.getDate() + n)
  return x.toISOString().slice(0, 10)
}
function newRow(date) { return { id: null, work_date: date, project_id: '', hours: 8, description: '', status: 'draft', editable: true, error: '' } }

async function loadProjects() {
  loadFlow()
  const q = form.user_id ? '?user_id=' + form.user_id : ''
  try { projects.value = (await api('/api/v1/timesheets/selectable-projects' + q)).data } catch (e) { error.value = e.message }
}
async function load() {
  rows.value = (await loadAll(api, '/api/v1/timesheets?user_id=' + me.id)).filter(r => r.user_id === me.id || !me.id)
}
function reset() {
  Object.assign(form, { id: null, user_id: '', work_date: today, hours: 8, project_id: '', description: '' })
  attachments.value = []
}
function validate(f) {
  if (!f.project_id) return '请选择关联项目'
  if (!f.work_date) return '请选择工作日期'
  const h = Number(f.hours)
  if (!h || h <= 0) return '工时必须大于 0'
  if (h > 24) return '单条工时不能超过 24 小时'
  return ''
}
function payload(f, submit) {
  const b = { project_id: Number(f.project_id), work_date: f.work_date, hours: Number(f.hours), description: f.description || '', submit }
  if (f.user_id) b.user_id = Number(f.user_id)
  return b
}
async function save(submit) {
  error.value = validate(form); notice.value = ''
  if (error.value) return
  try {
    if (form.id) {
      await api('/api/v1/timesheets/' + form.id, { method: 'PUT', body: JSON.stringify(payload(form, false)) })
      if (submit) await api('/api/v1/timesheets/' + form.id + '/submit', { method: 'POST' })
    } else {
      const body = await api('/api/v1/timesheets', { method: 'POST', body: JSON.stringify(payload(form, submit)) })
      if (!submit) { form.id = body.data.id }
    }
    notice.value = submit ? '已提交审批' : '草稿已保存'
    if (submit) reset()
    await load()
  } catch (e) { error.value = e.message }
}
async function edit(row) {
  mode.value = 'day'
  Object.assign(form, { id: row.id, user_id: '', work_date: row.work_date, hours: row.hours, project_id: row.project_id, description: row.description || '' })
  await openDetail(row, true)
  attachments.value = detail.value?.attachments || []
  detail.value = null
}
async function submit(row) {
  error.value = ''
  try { await api('/api/v1/timesheets/' + row.id + '/submit', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function withdraw(row) {
  error.value = ''
  try { await api('/api/v1/timesheets/' + row.id + '/withdraw', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function remove(row) {
  if (!confirm('确认删除这条草稿？')) return
  try { await api('/api/v1/timesheets/' + row.id, { method: 'DELETE' }); await load() } catch (e) { error.value = e.message }
}
async function openDetail(row, silent) {
  try { detail.value = (await api('/api/v1/timesheets/' + row.id)).data } catch (e) { if (!silent) error.value = e.message }
}
async function upload(e) {
  const file = e.target.files[0]; e.target.value = ''
  if (!file) return
  const data = new FormData(); data.append('file', file)
  try { await api('/api/v1/timesheets/' + form.id + '/attachments', { method: 'POST', body: data }); await edit({ ...form }) } catch (err) { error.value = err.message }
}
async function removeAttachment(id) {
  try { await api('/api/v1/attachments/' + id, { method: 'DELETE' }); attachments.value = attachments.value.filter(a => a.id !== id) } catch (e) { error.value = e.message }
}
async function submitChange() {
  changeError.value = ''
  if (!change.value.reason.trim()) { changeError.value = '修改原因必填'; return }
  try {
    await api('/api/v1/timesheets/' + change.value.row.id + '/change-request', { method: 'POST', body: JSON.stringify({ hours: Number(change.value.hours), description: change.value.description, reason: change.value.reason }) })
    change.value = null
    await load()
  } catch (e) { changeError.value = e.message }
}
function shiftWeek(n) { weekStart.value = addDays(weekStart.value, n); buildWeek() }
function buildWeek() {
  const end = addDays(weekStart.value, 6)
  weekRows.value = rows.value.filter(r => r.work_date >= weekStart.value && r.work_date <= end)
    .map(r => ({ ...r, editable: ['draft', 'rejected'].includes(r.status), error: '' }))
  if (!weekRows.value.some(r => r.editable)) weekRows.value.push(newRow(weekStart.value))
}
async function uploadWeek(r, e) {
  const file = e.target.files[0]; e.target.value = ''
  if (!file) return
  const data = new FormData(); data.append('file', file)
  try { await api('/api/v1/timesheets/' + r.id + '/attachments', { method: 'POST', body: data }); notice.value = '附件已上传' } catch (err) { r.error = err.message }
}
async function removeWeekRow(r, i) {
  if (r.id) {
    try { await api('/api/v1/timesheets/' + r.id, { method: 'DELETE' }) } catch (e) { r.error = e.message; return }
    await load()
  }
  weekRows.value.splice(i, 1)
}
async function saveWeek(submit) {
  error.value = ''; notice.value = ''
  let failed = 0
  for (const r of weekRows.value) {
    r.error = ''
    if (!r.editable) continue
    r.error = validate(r)
    if (r.error) { failed++; continue }
    try {
      let id = r.id
      if (id) await api('/api/v1/timesheets/' + id, { method: 'PUT', body: JSON.stringify(payload(r, false)) })
      else id = (await api('/api/v1/timesheets', { method: 'POST', body: JSON.stringify(payload(r, false)) })).data.id
      r.id = id
      if (submit) await api('/api/v1/timesheets/' + id + '/submit', { method: 'POST' })
    } catch (e) { r.error = e.message; failed++ }
  }
  await load()
  buildWeek()
  notice.value = failed ? failed + ' 行未保存，原因见行下方' : (submit ? '本周已按条提交审批' : '本周草稿已保存')
}
watch(() => form.project_id, loadFlow)
onMounted(() => { loadFlow() })
onMounted(async () => {
  const editId = sessionStorage.getItem('edit-timesheet')
  if (editId) sessionStorage.removeItem('edit-timesheet')
  await loadProjects()
  try { await load() } catch (e) { error.value = e.message }
  if (editId) { const row = rows.value.find(r => String(r.id) === editId); if (row) await edit(row) }
  try { limits.value = (await api('/api/v1/attachments/limits')).data } catch {}
  if ((me.permissions || []).includes('timesheet.proxy')) {
    try { proxyUsers.value = (await loadAll(api, '/api/v1/admin/users')).filter(u => u.id !== me.id).map(u => ({ id: u.id, display: (u.nickname || u.name) + ' / ' + u.login_name })) } catch {}
  }
})
</script>

<style scoped>
.entry-layout { display: grid; grid-template-columns: minmax(0, 1fr) 280px; gap: 16px; align-items: start; }
.entry-side { display: flex; flex-direction: column; gap: 12px; }
.flow-steps { margin: 8px 0 0 18px; padding: 0; }
.compare { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
</style>
