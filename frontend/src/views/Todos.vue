<template>
  <section class="panel">
    <div class="stats">
      <div class="stat"><div>全部待办</div><strong>{{ rows.length }}</strong></div>
      <div class="stat" v-for="(count, type) in counts" :key="type"><div>{{ typeText(type) }}</div><strong>{{ count }}</strong></div>
    </div>
    <div class="tabs">
      <button :class="{ active: type === '' }" @click="type = ''">全部</button>
      <button v-for="item in types" :key="item" :class="{ active: type === item }" @click="type = item">{{ typeText(item) }}</button>
    </div>
    <ListToolbar list="todos" :selected="selected" :rows="visible" label-key="type" :fields="['status']" @done="load" />
    <p class="muted">查询条件中的创建人、创建时间、更新人、更新时间为产品侧建议，George 未逐项确认。</p>
    <div class="filters">
      <input v-model="keyword" placeholder="项目或提交人" />
      <select v-model="overdue"><option value="">是否超时</option><option value="yes">已超时</option><option value="no">未超时</option></select>
    </div>
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th></th><th>类型</th><th>项目</th><th>提交人</th><th>提交时间</th><th>等待</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th><th></th></tr></thead>
      <tbody>
        <tr v-for="row in visible" :key="row.id">
          <td><input type="checkbox" :value="row.id" v-model="selected" /></td>
          <td><span class="tag" :class="row.is_overdue ? 'red' : 'yellow'">{{ typeText(row.type) }}</span></td>
          <td>{{ row.timesheet?.project_code }} {{ row.timesheet?.project_name }}</td>
          <td>{{ row.timesheet?.user_name }}</td>
          <td>{{ formatTime(row.timesheet?.submitted_at || row.created_at) }}</td>
          <td :class="{ error: row.is_overdue }">{{ row.wait_text || '处理中' }}{{ row.is_overdue && row.overdue_text ? '，超时 ' + row.overdue_text : '' }}</td>
          <td>{{ row.timesheet?.created_by_name }}</td>
          <td>{{ formatTime(row.created_at) }}</td>
          <td>{{ row.timesheet?.updated_by_name }}</td>
          <td>{{ formatTime(row.timesheet?.updated_at) }}</td>
          <td><button class="ghost" @click="open(row)">{{ actionText(row.type) }}</button></td>
        </tr>
      </tbody>
    </table>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'
import { includesText } from '../list'
import { formatTime } from '../session'

const router = useRouter()
const rows = ref([])
const counts = ref({})
const type = ref('')
const keyword = ref('')
const overdue = ref('')
const selected = ref([])
const error = ref('')
const types = ['pending_approval', 'rejected_to_revise', 'approval_overdue', 'pending_assignee']

const visible = computed(() => rows.value.filter(row => {
  if (type.value && row.type !== type.value) return false
  if (overdue.value === 'yes' && !row.is_overdue) return false
  if (overdue.value === 'no' && row.is_overdue) return false
  const sheet = row.timesheet || {}
  return includesText((sheet.project_name || '') + (sheet.user_name || ''), keyword.value)
}))

function typeText(value) {
  return ({ pending_approval: '待审批', rejected_to_revise: '被驳回待修改', approval_overdue: '审批超时', pending_assignee: '待指定审批人' })[value] || value
}
function actionText(value) {
  return value === 'rejected_to_revise' ? '去修改' : '去处理'
}
function open(row) {
  if (row.type === 'rejected_to_revise') router.push('/my-timesheets')
  else router.push('/approvals')
}
async function load() {
  error.value = ''
  try {
    rows.value = (await api('/api/v1/todos')).data || []
    counts.value = (await api('/api/v1/todos/count')).data || {}
  } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
