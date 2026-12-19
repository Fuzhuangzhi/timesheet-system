<template>
  <h2>系统监控</h2>
  <button @click="load">刷新</button>
  <p v-if="error" class="error">{{ error }}</p>
  <div class="row">
    <div class="card" v-for="m in metrics" :key="m.key"><div class="muted">{{ m.label }}</div><strong>{{ fmt(current[m.key]) }}</strong></div>
  </div>
  <h3>历史采样</h3>
  <DataTable :rows="history" :columns="columns" />
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { fmt } from '../components/table'
const current = ref({}); const history = ref([]); const error = ref('')
const metrics = [
  { key: 'cpu_percent', label: 'CPU %' }, { key: 'memory_percent', label: '内存 %' }, { key: 'disk_percent', label: '磁盘 %' },
  { key: 'db_connections', label: '数据库连接' }, { key: 'db_storage_bytes', label: '数据库存储' }, { key: 'sampled_at', label: '采样时间' }
]
const columns = metrics.map(m => ({ key: m.key, label: m.label, time: m.key === 'sampled_at' }))
async function load() {
  error.value = ''
  try { current.value = (await api('/api/v1/monitor/current')).data; history.value = (await api('/api/v1/monitor/history')).data } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
