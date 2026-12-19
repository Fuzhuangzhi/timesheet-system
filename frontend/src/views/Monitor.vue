<template>
  <section class="panel">
    <p class="muted">每 5 秒刷新。数据库存储占用和连接数分开显示。趋势只保留最近 1 小时。</p>
    <div class="stats">
      <div class="stat"><div>CPU 占用率</div><strong>{{ pct(current.cpu_percent) }}</strong></div>
      <div class="stat"><div>内存占用率</div><strong>{{ pct(current.memory_percent) }}</strong></div>
      <div class="stat"><div>磁盘占用率</div><strong>{{ pct(current.disk_percent) }}</strong></div>
      <div class="stat"><div>数据库存储</div><strong>{{ size(current.db_storage_bytes) }}</strong></div>
    </div>
    <h3>服务状态</h3>
    <table>
      <thead><tr><th>服务</th><th>状态</th><th>说明</th></tr></thead>
      <tbody>
        <tr v-for="row in current.services || []" :key="row.name">
          <td>{{ row.name }}</td>
          <td>{{ row.status }}</td>
          <td>{{ row.note }}</td>
        </tr>
        <tr>
          <td>数据库连接数</td>
          <td>{{ current.db_connections }}</td>
          <td>与存储占用分开显示</td>
        </tr>
      </tbody>
    </table>
    <h3>最近 1 小时趋势</h3>
    <div class="bars">
      <div v-for="(row, index) in history" :key="index" class="bar-item">
        <span :style="{ height: Math.max(8, Number(row.cpu_percent) || 0) + 'px' }"></span>
        <small>{{ pct(row.cpu_percent) }}</small>
      </div>
    </div>
    <p v-if="error" class="error">{{ error }}</p>
  </section>
</template>

<script setup>
import { onMounted, onUnmounted, ref } from 'vue'
import { api } from '../api'

const current = ref({})
const history = ref([])
const error = ref('')
let timer
function pct(value) { return value == null ? '-' : Number(value).toFixed(1) + '%' }
function size(value) { return value == null ? '-' : (Number(value) / 1024 / 1024).toFixed(1) + ' MB' }
async function load() {
  try {
    current.value = (await api('/api/v1/monitor/current')).data || {}
    history.value = (await api('/api/v1/monitor/history')).data || []
  } catch (e) { error.value = e.message }
}
onMounted(() => { load(); timer = setInterval(load, 5000) })
onUnmounted(() => clearInterval(timer))
</script>
