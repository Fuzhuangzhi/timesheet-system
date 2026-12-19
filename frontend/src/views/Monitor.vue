<template>
  <section class="panel">
    <p class="muted">每 5 秒刷新。数据库存储占用和连接数分开显示。</p>
    <div class="stats">
      <div class="stat"><div>CPU 占用率</div><strong>{{ pct(current.cpu_percent) }}</strong></div>
      <div class="stat"><div>内存占用率</div><strong>{{ pct(current.memory_percent) }}</strong></div>
      <div class="stat"><div>磁盘占用率</div><strong>{{ pct(current.disk_percent) }}</strong></div>
      <div class="stat"><div>数据库存储</div><strong>{{ size(current.db_storage_bytes) }}</strong></div>
      <div class="stat"><div>数据库连接数</div><strong>{{ current.db_connections }}</strong></div>
    </div>
    <h3>最近趋势</h3>
    <div class="bars">
      <span v-for="(row, index) in history" :key="index" :style="{ height: Math.max(8, Number(row.cpu_percent) || 0) + 'px' }"></span>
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
    history.value = ((await api('/api/v1/monitor/history')).data || []).slice(-12)
  } catch (e) { error.value = e.message }
}
onMounted(() => { load(); timer = setInterval(load, 5000) })
onUnmounted(() => clearInterval(timer))
</script>
