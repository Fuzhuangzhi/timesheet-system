<template>
  <section class="panel">
    <div class="filters">
      <input v-model="start" type="date" />
      <input v-model="end" type="date" />
      <select v-model="group"><option value="user">按人员</option><option value="project">按项目</option><option value="department">按部门</option><option value="date">按日期</option></select>
      <select v-model="departmentId"><option value="">全部部门</option><option v-for="item in departments" :key="item.id" :value="String(item.id)">{{ item.name }}</option></select>
      <select v-model="projectId"><option value="">全部项目</option><option v-for="item in projects" :key="item.id" :value="String(item.id)">{{ item.code }} {{ item.name }}</option></select>
      <label><input type="checkbox" v-model="includePending" /> 包含审批中</label>
      <button class="ghost" @click="load">查询</button>
    </div>
    <p class="muted">默认只统计已通过工时。草稿和已驳回不计入。审批中工时单独列出。</p>
    <ListToolbar list="statistics" :selected="selected" :rows="tableRows" label-key="label" :fields="['label']" @done="load" />
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th></th><th>汇总对象</th><th>已通过工时</th><th>审批中工时</th><th>计入统计</th></tr></thead>
      <tbody>
        <tr v-for="row in tableRows" :key="row.key">
          <td><input type="checkbox" :value="row.id" v-model="selected" /></td>
          <td>{{ row.label }}</td>
          <td>{{ row.approved_hours }}</td>
          <td class="muted">{{ row.pending_hours }}</td>
          <td>{{ row.hours }}</td>
        </tr>
      </tbody>
    </table>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'

const start = ref('')
const end = ref('')
const group = ref('user')
const departmentId = ref('')
const projectId = ref('')
const includePending = ref(false)
const list = ref([])
const departments = ref([])
const projects = ref([])
const selected = ref([])
const error = ref('')
const tableRows = computed(() => list.value.map(row => ({ ...row, id: Number(row.key) || row.key })))

async function load() {
  error.value = ''
  const path = group.value === 'project' ? 'by-project' : group.value === 'department' ? 'by-department' : group.value === 'date' ? 'by-date' : 'by-user'
  const query = new URLSearchParams({ include_pending: String(includePending.value) })
  if (start.value) query.set('start_date', start.value)
  if (end.value) query.set('end_date', end.value)
  if (departmentId.value) query.set('department_id', departmentId.value)
  if (projectId.value) query.set('project_id', projectId.value)
  try { list.value = (await api('/api/v1/statistics/' + path + '?' + query)).data || [] } catch (e) { error.value = e.message }
}
onMounted(async () => {
  try {
    departments.value = (await api('/api/v1/departments')).data || []
    projects.value = (await api('/api/v1/projects?page_size=100')).data || []
  } catch (e) { error.value = e.message }
  await load()
})
</script>
