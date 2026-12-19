<template>
  <section class="panel">
    <div class="tabs">
      <button @click="$router.push('/timesheets/day')">按天填报</button>
      <button class="active">按周填报</button>
    </div>
    <div class="row">
      <button class="ghost" @click="shift(-7)">上一周</button>
      <strong>{{ start }} 至 {{ end }}</strong>
      <button class="ghost" @click="shift(7)">下一周</button>
      <button class="ghost" @click="addRow">添加一行</button>
      <button class="primary" :disabled="busy" @click="submitWeek">提交本周审批</button>
    </div>
    <ListToolbar list="timesheets" :selected="selected" :rows="weekRows" label-key="work_date" :fields="['hours', 'description']" @done="load" />
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th></th><th>日期</th><th>项目</th><th>工时</th><th>工作内容</th><th>状态</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th></tr></thead>
      <tbody>
        <tr v-for="(row, index) in weekRows" :key="row.id || ('new-' + index)">
          <td><input v-if="row.id" type="checkbox" :value="row.id" v-model="selected" /></td>
          <td><input v-model="row.work_date" type="date" :disabled="locked(row)" /></td>
          <td>
            <select v-model="row.project_id" :disabled="locked(row)">
              <option disabled value="">选择项目</option>
              <option v-for="item in projects" :key="item.id" :value="item.id">{{ item.code }} {{ item.name }}</option>
            </select>
          </td>
          <td><input v-model="row.hours" :disabled="locked(row)" /></td>
          <td><input v-model="row.description" :disabled="locked(row)" /></td>
          <td>{{ row.status || '未保存' }}</td>
          <td>{{ row.created_by_name }}</td>
          <td>{{ row.created_at }}</td>
          <td>{{ row.updated_by_name }}</td>
          <td>{{ row.updated_at }}</td>
        </tr>
      </tbody>
    </table>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'
import { rows } from '../list'
import { currentUser } from '../session'

const projects = ref([])
const sheets = ref([])
const drafts = ref([])
const selected = ref([])
const error = ref('')
const busy = ref(false)
const cursor = ref(monday(new Date()))
const start = computed(() => cursor.value)
const end = computed(() => addDays(cursor.value, 6))
const weekRows = computed(() => {
  const saved = sheets.value.filter(row => row.work_date >= start.value && row.work_date <= end.value)
  return [...saved, ...drafts.value]
})

function monday(date) {
  const d = new Date(date)
  const day = d.getDay() || 7
  d.setDate(d.getDate() - day + 1)
  return d.toISOString().slice(0, 10)
}
function addDays(text, days) {
  const d = new Date(text)
  d.setDate(d.getDate() + days)
  return d.toISOString().slice(0, 10)
}
function shift(days) { cursor.value = addDays(cursor.value, days); drafts.value = [] }
function locked(row) { return row.status === 'pending' || row.status === 'approved' }
function addRow() { drafts.value.push({ work_date: start.value, project_id: '', hours: '8', description: '' }) }

async function load() {
  projects.value = (await api('/api/v1/timesheets/selectable-projects')).data || []
  const mine = currentUser().id
  sheets.value = (await rows('/api/v1/timesheets')).filter(row => row.user_id === mine)
}
async function submitWeek() {
  error.value = ''
  busy.value = true
  try {
    const items = weekRows.value.filter(row => !locked(row)).map(row => ({
      id: row.id, project_id: row.project_id, work_date: row.work_date, hours: Number(row.hours), description: row.description
    }))
    if (items.some(item => !item.project_id)) throw new Error('每一行都必须关联项目')
    if (items.some(item => !(item.hours > 0) || item.hours > 24)) throw new Error('单条工时必须大于 0 且不超过 24 小时')
    await api('/api/v1/timesheets/week', { method: 'POST', body: JSON.stringify({ items, submit: true }) })
    drafts.value = []
    await load()
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
onMounted(() => load().catch(e => { error.value = e.message }))
</script>
