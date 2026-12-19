<template>
  <div class="screen">
    <div class="row">
      <h1>{{ data.name || '可视化大屏' }}</h1>
      <span>{{ now }} · 每 {{ data.refresh_seconds || 10 }} 秒刷新</span>
    </div>
    <div v-for="(widget, index) in widgets" :key="index" class="panel" style="margin-top:12px">
      <h3>{{ widget.title }}</h3>
      <div v-if="widget.type === 'metric'" class="stat"><strong>{{ metric(widget) }}</strong></div>
      <div v-else-if="widget.source === 'unreported'">
        <p class="stat"><strong>{{ (data.unreported || []).length }}</strong> 人今日未申报</p>
        <table>
          <thead><tr><th>人员</th><th>状态</th></tr></thead>
          <tbody>
            <tr v-for="row in data.unreported || []" :key="row.id"><td>{{ row.label }}</td><td>{{ row.status }}</td></tr>
          </tbody>
        </table>
      </div>
      <div v-else-if="widget.type === 'bar' || widget.type === 'line' || widget.type === 'pie'" class="bars">
        <div v-for="row in series(widget)" :key="row.key" class="bar-item">
          <span :style="{ height: height(series(widget), row.hours) }" :title="row.label + ' ' + row.hours"></span>
          <small>{{ row.label }} {{ row.hours }}</small>
        </div>
      </div>
      <table v-else>
        <thead><tr><th>对象</th><th>工时或状态</th></tr></thead>
        <tbody>
          <tr v-for="row in series(widget)" :key="row.key || row.id"><td>{{ row.label || row.user_name }}</td><td>{{ row.hours || row.status }}</td></tr>
        </tbody>
      </table>
    </div>
    <p v-if="!widgets.length" class="muted">这个方案还没有选择图表。</p>
    <p v-if="error" class="error">{{ error }}</p>
  </div>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { api } from '../api'

const route = useRoute()
const data = ref({})
const error = ref('')
const now = ref('')
let timer
const widgets = computed(() => data.value.widgets || [])

function series(widget) {
  if (widget.source === 'by_user' || widget.type === 'rank') return data.value.by_user || []
  if (widget.source === 'by_department') return data.value.by_department || []
  if (widget.source === 'overdue' || widget.type === 'overdue') return data.value.overdue || []
  if (widget.source === 'unreported') return data.value.unreported || []
  if (widget.source === 'by_date') return data.value.by_date || []
  if (widget.source === 'status_counts') {
    return Object.entries(data.value.status_counts || {}).map(([key, value]) => ({ key, label: key, hours: value }))
  }
  return data.value.by_project || []
}
function metric(widget) {
  if (widget.source === 'overdue') return (data.value.overdue || []).length
  if (widget.source === 'unreported') return (data.value.unreported || []).length
  return (data.value.by_project || []).reduce((sum, row) => sum + Number(row.hours || 0), 0)
}
function height(rows, hours) {
  const max = Math.max(...rows.map(row => Number(row.hours) || 0), 1)
  return Math.max(8, (Number(hours) || 0) / max * 160) + 'px'
}
function schedule() {
  clearInterval(timer)
  const seconds = Math.max(5, Number(data.value.refresh_seconds) || 10)
  timer = setInterval(load, seconds * 1000)
}
async function load() {
  try {
    data.value = (await api('/api/v1/dashboards/' + route.params.id + '/data')).data || {}
    now.value = new Date().toLocaleString()
    schedule()
  } catch (e) { error.value = e.message }
}
onMounted(() => {
  load()
})
onUnmounted(() => clearInterval(timer))
</script>
