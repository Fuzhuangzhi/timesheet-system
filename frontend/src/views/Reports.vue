<template>
  <section class="panel split">
    <div>
      <button class="primary" @click="create">新建报表</button>
      <ListToolbar list="reports" :selected="selected" :rows="reports" label-key="name" :fields="['name']" @done="load" />
      <p v-if="!reports.length" class="muted">还没有报表方案。点击“新建报表”开始设计。</p>
      <div class="side-list">
        <button v-for="item in reports" :key="item.id" :class="{ active: current?.id === item.id }" @click="open(item)">
          <input type="checkbox" :value="item.id" v-model="selected" @click.stop />
          {{ item.name }}
          <div class="muted">{{ item.created_by_name }} {{ item.created_at }}</div>
          <div class="muted">{{ item.updated_by_name }} {{ item.updated_at }}</div>
        </button>
      </div>
    </div>
    <div v-if="current">
      <label>方案名称</label><input v-model="current.name" />
      <label>统计口径</label>
      <select v-model="current.metric_scope"><option value="approved">仅已通过</option><option value="pending">含审批中</option><option value="all">全部提交</option></select>
      <label>统计维度</label>
      <select v-model="dimension">
        <option value="user">人员</option>
        <option value="project">项目</option>
        <option value="department">部门</option>
        <option value="date">日期</option>
      </select>
      <label>展示方式</label>
      <select v-model="current.display_type">
        <option value="table">表格</option>
        <option value="bar">柱状图</option>
        <option value="line">折线图</option>
        <option value="pie">饼图</option>
        <option value="chart_table">图表加表格</option>
      </select>
      <label>开始日期</label><input v-model="filters.start_date" type="date" />
      <label>结束日期</label><input v-model="filters.end_date" type="date" />
      <label>审批状态</label>
      <select v-model="filters.status"><option value="">全部</option><option value="approved">已通过</option><option value="pending">审批中</option><option value="rejected">已驳回</option><option value="draft">草稿</option></select>
      <label>部门</label>
      <select v-model="filters.department_id"><option value="">全部部门</option><option v-for="item in departments" :key="item.id" :value="String(item.id)">{{ item.name }}</option></select>
      <label>项目</label>
      <select v-model="filters.project_id"><option value="">全部项目</option><option v-for="item in projects" :key="item.id" :value="String(item.id)">{{ item.code }} {{ item.name }}</option></select>
      <label>人员</label>
      <select v-model="filters.user_id"><option value="">全部人员</option><option v-for="item in users" :key="item.id" :value="String(item.id)">{{ item.display }}</option></select>
      <h3>显示字段</h3>
      <div v-for="(field, index) in fields" :key="field" class="row">
        <span>{{ field }}</span>
        <button class="ghost" @click="moveField(index, -1)">上移</button>
        <button class="ghost" @click="fields.splice(index, 1)">移除</button>
      </div>
      <label v-for="field in fieldOptions" :key="field"><input type="checkbox" :checked="fields.includes(field)" @change="toggleField(field, $event.target.checked)" /> {{ field }}</label>
      <div class="row">
        <button class="primary" @click="save">保存方案</button>
        <button class="ghost" @click="preview">预览</button>
        <button class="ghost" @click="exportRows">导出结果</button>
      </div>
      <p v-if="error" class="error">{{ error }}</p>
      <div v-if="showChart" class="bars">
        <div v-for="row in previewRows" :key="row.key" class="bar-item">
          <span :style="{ height: barHeight(row.hours) }" :title="row.label + ' ' + row.hours"></span>
          <small>{{ row.label }} {{ row.hours }}</small>
        </div>
      </div>
      <ListToolbar v-if="showTable" list="statistics" :selected="resultSelected" :rows="resultRows" label-key="label" :fields="['label']" @done="preview" />
      <table v-if="showTable">
        <thead><tr><th></th><th>对象</th><th v-for="field in fields" :key="field">{{ field }}</th></tr></thead>
        <tbody>
          <tr v-for="row in resultRows" :key="row.key">
            <td><input type="checkbox" :value="row.id" v-model="resultSelected" /></td>
            <td>{{ row.label }}</td>
            <td v-for="field in fields" :key="field">{{ cell(row, field) }}</td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'

const reports = ref([])
const current = ref(null)
const selected = ref([])
const previewRows = ref([])
const dimension = ref('project')
const fields = ref(['已通过工时', '审批中工时'])
const fieldOptions = ['人数', '已通过工时', '人均工时', '审批中工时', '被驳回数']
const filters = reactive({ start_date: '', end_date: '', status: '', department_id: '', project_id: '', user_id: '' })
const departments = ref([])
const projects = ref([])
const users = ref([])
const resultSelected = ref([])
const resultRows = computed(() => previewRows.value.map(row => ({ ...row, id: Number(row.key) || row.key })))
const error = ref('')
const showChart = computed(() => current.value && current.value.display_type !== 'table')
const showTable = computed(() => !current.value || current.value.display_type === 'table' || current.value.display_type === 'chart_table')

async function load() { reports.value = (await api('/api/v1/reports')).data || [] }
function create() {
  current.value = { name: '新报表', metric_scope: 'approved', display_type: 'table', share_scope: 'private' }
  previewRows.value = []
}
async function open(item) {
  current.value = { ...item }
  dimension.value = (item.dimensions && item.dimensions[0]) || 'project'
  fields.value = item.fields && item.fields.length ? [...item.fields] : ['已通过工时']
  Object.assign(filters, { start_date: '', end_date: '', status: '', department_id: '', project_id: '', user_id: '', ...(item.filters || {}) })
  await preview()
}
function toggleField(field, checked) {
  if (checked && !fields.value.includes(field)) fields.value.push(field)
  if (!checked) fields.value = fields.value.filter(item => item !== field)
}
function moveField(index, delta) {
  const target = index + delta
  if (target < 0 || target >= fields.value.length) return
  const [field] = fields.value.splice(index, 1)
  fields.value.splice(target, 0, field)
}
function payload() {
  const clean = {}
  if (filters.start_date) clean.start_date = filters.start_date
  if (filters.end_date) clean.end_date = filters.end_date
  if (filters.status) clean.status = filters.status
  if (filters.department_id) clean.department_id = filters.department_id
  if (filters.project_id) clean.project_id = filters.project_id
  if (filters.user_id) clean.user_id = filters.user_id
  return { ...current.value, dimensions: [dimension.value], fields: fields.value, filters: clean }
}
async function save() {
  error.value = ''
  try {
    if (current.value.id) await api('/api/v1/reports/' + current.value.id, { method: 'PUT', body: JSON.stringify(payload()) })
    else {
      const body = await api('/api/v1/reports', { method: 'POST', body: JSON.stringify(payload()) })
      current.value.id = body.data.id
    }
    await load()
    await preview()
  } catch (e) { error.value = e.message }
}
async function preview() {
  error.value = ''
  try {
    if (!current.value?.id) {
      const path = dimension.value === 'user' ? 'by-user' : dimension.value === 'department' ? 'by-department' : dimension.value === 'date' ? 'by-date' : 'by-project'
      const metric = current.value.metric_scope || 'approved'
      const query = new URLSearchParams({ metric_scope: metric, include_pending: String(metric !== 'approved') })
      if (filters.start_date) query.set('start_date', filters.start_date)
      if (filters.end_date) query.set('end_date', filters.end_date)
      if (filters.status) query.set('status', filters.status)
      if (filters.department_id) query.set('department_id', filters.department_id)
      if (filters.project_id) query.set('project_id', filters.project_id)
      if (filters.user_id) query.set('user_id', filters.user_id)
      previewRows.value = (await api('/api/v1/statistics/' + path + '?' + query)).data || []
      return
    }
    previewRows.value = (await api('/api/v1/reports/' + current.value.id + '/data')).data.rows || []
  } catch (e) { error.value = e.message }
}
function cell(row, field) {
  if (field === '已通过工时') return row.approved_hours
  if (field === '审批中工时') return row.pending_hours
  if (field === '人均工时' || field === '人数') return row.hours
  return row.hours
}
function exportRows() {
  const header = ['对象', ...fields.value]
  const lines = [header.join(',')]
  for (const row of previewRows.value) lines.push([row.label, ...fields.value.map(field => cell(row, field))].join(','))
  const blob = new Blob([lines.join('\n')], { type: 'text/csv;charset=utf-8' })
  const url = URL.createObjectURL(blob)
  const a = document.createElement('a')
  a.href = url
  a.download = (current.value?.name || 'report') + '.csv'
  a.click()
  URL.revokeObjectURL(url)
}
function barHeight(hours) {
  const max = Math.max(...previewRows.value.map(row => Number(row.hours) || 0), 1)
  return Math.max(8, (Number(hours) || 0) / max * 160) + 'px'
}
onMounted(async () => {
  try {
    await load()
    departments.value = (await api('/api/v1/departments')).data || []
    projects.value = (await api('/api/v1/projects?page_size=100')).data || []
    users.value = (await api('/api/v1/directory/users')).data || []
  } catch (e) { error.value = e.message }
})
</script>
