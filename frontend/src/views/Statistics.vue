<template>
  <h2>工时统计</h2>
  <div class="tabs">
    <button v-for="g in groups" :key="g.key" :class="{ active: group === g.key }" @click="group = g.key; load()">{{ g.label }}</button>
  </div>
  <div class="row">
    <input type="date" v-model="from" /><span>至</span><input type="date" v-model="to" />
    <select v-model="scope"><option value="approved">仅已通过</option><option value="pending">已通过 + 审批中</option></select>
    <button @click="load">查询</button>
    <button @click="exportCsv">导出</button>
  </div>
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="rows" :columns="columns" />
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
const groups = [{ key: 'by-user', label: '按人员' }, { key: 'by-project', label: '按项目' }, { key: 'by-department', label: '按部门' }]
const group = ref('by-user'); const from = ref(''); const to = ref(''); const scope = ref('approved'); const rows = ref([]); const error = ref('')
const columns = computed(() => {
  const first = rows.value[0] || { name: '', hours: '' }
  return Object.keys(first).filter(k => !['id', 'key'].includes(k)).map(k => ({ key: k, label: { name: '名称', label: '名称', hours: '工时', total_hours: '工时', count: '条数' }[k] || k }))
})
async function load() {
  error.value = ''
  const q = new URLSearchParams()
  if (from.value) q.set('start_date', from.value)
  if (to.value) q.set('end_date', to.value)
  q.set('include_pending', scope.value === 'pending')
  try { rows.value = (await api('/api/v1/statistics/' + group.value + '?' + q)).data } catch (e) { error.value = e.message }
}
function exportCsv() {
  const cols = columns.value
  const lines = [cols.map(c => c.label).join(','), ...rows.value.map(r => cols.map(c => JSON.stringify(r[c.key] ?? '')).join(','))]
  const url = URL.createObjectURL(new Blob(['\ufeff' + lines.join('\n')], { type: 'text/csv' }))
  const a = document.createElement('a'); a.href = url; a.download = '工时统计.csv'; a.click(); URL.revokeObjectURL(url)
}
onMounted(load)
</script>
