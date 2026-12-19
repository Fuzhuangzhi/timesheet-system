<template>
  <h2>我的申报</h2>
  <div class="row">
    <input type="date" v-model="f.from" /><span>至</span><input type="date" v-model="f.to" />
    <select v-model="f.project"><option value="">全部项目</option><option v-for="p in projects" :key="p" :value="p">{{ p }}</option></select>
    <select v-model="f.status"><option value="">全部状态</option><option v-for="s in ['draft','pending','approved','rejected']" :key="s" :value="s">{{ statusText(s) }}</option></select>
    <button class="primary" @click="goEntry">新建申报</button>
  </div>
  <div class="row">
    <input v-model="f.keyword" placeholder="工作内容" />
    <input v-model="f.created_by" placeholder="创建人" />
    <input type="date" v-model="f.created_from" /><span>创建时间范围</span><input type="date" v-model="f.created_to" />
    <input v-model="f.updated_by" placeholder="更新人" />
    <input type="date" v-model="f.updated_from" /><span>更新时间范围</span><input type="date" v-model="f.updated_to" />
    <button @click="Object.keys(f).forEach(k => f[k] = '')">重置</button>
  </div>
  <p class="muted">只显示本人的申报。导入只工作在保存为草稿，必须关联项目，并遵守单条和每日累计不超过 24 小时。导入不会越过审批直接完成或记为已通过。导出只包含本人有权查看的记录。</p>
  <ListTools list-key="timesheets" :selected="selected" :batch-fields="batchFields" @changed="reload" />
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="filtered" :columns="columns" selectable v-model="selected">
    <template #actions="{ row }">
      <button @click="show(row)">查看</button>
      <button v-if="['draft', 'rejected'].includes(row.status)" @click="goEdit(row)">{{ row.status === 'rejected' ? '修改后重新提交' : '编辑' }}</button>
      <button v-if="row.status === 'pending'" @click="withdraw(row)">撤回</button>
      <button v-if="row.status === 'approved'" @click="change = { row, hours: row.hours, description: row.description, reason: '' }">申请修改</button>
      <button v-if="row.status === 'draft'" class="danger" @click="pendingDelete = row">删除</button>
    </template>
  </DataTable>
  <div v-if="change" class="dialog-mask" @click.self="change = null">
    <div class="card">
      <h3>已通过记录的修改申请</h3>
      <div class="compare">
        <div><h4>原内容</h4><p>工时：{{ change.row.hours }}</p><p>工作内容：{{ change.row.description }}</p></div>
        <div><h4>修改后内容</h4>
          <div class="field"><label>修改后工时</label><input type="number" step="0.5" v-model="change.hours" /></div>
          <div class="field"><label>修改后工作内容</label><textarea v-model="change.description"></textarea></div>
        </div>
      </div>
      <div class="field"><label>修改原因 *</label><textarea v-model="change.reason"></textarea></div>
      <p v-if="changeError" class="error">{{ changeError }}</p>
      <div class="row"><button class="primary" @click="submitChange">提交申请</button><button @click="change = null">取消</button></div>
    </div>
  </div>
  <div v-if="pendingDelete" class="dialog-mask" @click.self="pendingDelete = null">
    <div class="card">
      <h3>确认删除</h3>
      <p>删除 {{ pendingDelete.work_date }} {{ pendingDelete.project_name }} 这条申报？</p>
      <div class="row"><button class="danger" @click="removeRow">确认删除</button><button @click="pendingDelete = null">取消</button></div>
    </div>
  </div>
  <div v-if="detail" class="drawer">
    <button @click="detail = null">关闭</button>
    <h3>工时详情</h3>
    <p>{{ detail.work_date }} {{ detail.project_name }} {{ detail.hours }} 小时，{{ statusText(detail.status) }}</p>
    <p>{{ detail.description }}</p>
    <div v-for="(r, i) in detail.records || []" :key="i">{{ fmt(r.created_at) }} {{ r.action }} {{ r.comment }}</div>
  </div>
</template>
<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api, currentUser } from '../api'
import DataTable from '../components/DataTable.vue'
import ListTools from '../components/ListTools.vue'
import { AUDIT_COLUMNS, fmt, inRange, loadAll, matchText, statusText } from '../components/table'
const me = currentUser()
const rows = ref([]); const selected = ref([]); const error = ref(''); const detail = ref(null)
const change = ref(null); const changeError = ref(''); const pendingDelete = ref(null)
const f = reactive({ project: '', status: '', from: '', to: '', keyword: '', created_by: '', created_from: '', created_to: '', updated_by: '', updated_from: '', updated_to: '' })
const batchFields = [
  { key: 'hours', label: '工时' },
  { key: 'description', label: '工作内容' },
  { key: 'work_date', label: '工作日期' }
]
const columns = [
  { key: 'sheet_no', label: '申报单号', get: r => 'TS-' + String(r.work_date || '').replaceAll('-', '') + '-' + String(r.id).padStart(4, '0') },
  { key: 'work_date', label: '工作日期' },
  { key: 'project_name', label: '关联项目' },
  { key: 'hours', label: '工时' },
  { key: 'description', label: '工作内容' },
  { key: 'status', label: '状态', status: true },
  ...AUDIT_COLUMNS
]
const projects = computed(() => [...new Set(rows.value.map(r => r.project_name).filter(Boolean))])
const filtered = computed(() => rows.value.filter(r =>
  (!f.project || r.project_name === f.project) &&
  (!f.status || r.status === f.status) && inRange(r.work_date, f.from, f.to) &&
  matchText(r.description, f.keyword) &&
  matchText(r.created_by_name, f.created_by) && inRange(r.created_at, f.created_from, f.created_to) &&
  matchText(r.updated_by_name, f.updated_by) && inRange(r.updated_at, f.updated_from, f.updated_to)))
function goEntry() { window.dispatchEvent(new CustomEvent('timesheet-page', { detail: 'my-timesheets' })) }
function goEdit(row) { sessionStorage.setItem('edit-timesheet', String(row.id)); goEntry() }
async function reload() {
  error.value = ''; selected.value = []
  try { rows.value = (await loadAll(api, '/api/v1/timesheets?user_id=' + me.id)).filter(r => r.user_id === me.id) } catch (e) { error.value = e.message }
}
async function show(row) {
  try { detail.value = (await api('/api/v1/timesheets/' + row.id)).data } catch (e) { error.value = e.message }
}
async function withdraw(row) {
  try { await api('/api/v1/timesheets/' + row.id + '/withdraw', { method: 'POST' }); await reload() } catch (e) { error.value = e.message }
}
async function submitChange() {
  changeError.value = ''
  if (!change.value.reason.trim()) { changeError.value = '修改原因必填'; return }
  try {
    await api('/api/v1/timesheets/' + change.value.row.id + '/change-request', { method: 'POST', body: JSON.stringify({ hours: Number(change.value.hours), description: change.value.description, reason: change.value.reason }) })
    change.value = null
    await reload()
  } catch (e) { changeError.value = e.message }
}
async function removeRow() {
  try {
    await api('/api/v1/timesheets/' + pendingDelete.value.id, { method: 'DELETE' })
    pendingDelete.value = null
    await reload()
  } catch (e) { error.value = e.message; pendingDelete.value = null }
}
onMounted(reload)
</script>

<style scoped>
.compare { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
</style>
