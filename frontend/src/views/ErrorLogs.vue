<template>
  <section class="panel">
    <p class="muted">实时刷新中。新错误会自动出现。</p>
    <div class="stats">
      <div class="stat"><div>调用次数</div><strong>{{ summary.call_count || 0 }}</strong></div>
      <div class="stat"><div>错误次数</div><strong>{{ summary.error_count || 0 }}</strong></div>
      <div class="stat"><div>错误率</div><strong>{{ summary.error_rate || 0 }}%</strong></div>
      <div class="stat"><div>最近一次错误</div><strong>{{ formatTime(summary.last_error_at) || '-' }}</strong></div>
    </div>
    <div class="filters">
      <input v-model="start" type="date" />
      <input v-model="end" type="date" />
      <input v-model="keyword" placeholder="接口" />
      <input v-model="statusCode" placeholder="状态码" />
      <select v-model="level"><option value="">全部级别</option><option value="error">error</option><option value="warn">warn</option></select>
      <button class="ghost" @click="load">查询</button>
    </div>
    <ListToolbar list="error-logs" :selected="selected" :rows="visible" label-key="path" :fields="['message']" @done="load" />
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th></th><th>时间</th><th>级别</th><th>接口</th><th>状态码</th><th>错误信息</th><th>用户</th><th>耗时</th><th>请求编号</th></tr></thead>
      <tbody>
        <tr v-for="row in visible" :key="row.id" @click="open(row.id)">
          <td><input type="checkbox" :value="row.id" v-model="selected" @click.stop /></td>
          <td>{{ formatTime(row.created_at) }}</td>
          <td>{{ row.level }}</td>
          <td>{{ row.method }} {{ row.path }}</td>
          <td>{{ row.status_code }}</td>
          <td>{{ row.message }}</td>
          <td>{{ row.user_name || row.user_id || '' }}</td>
          <td>{{ row.duration_ms == null ? '' : row.duration_ms + ' ms' }}</td>
          <td>{{ row.request_id }}</td>
        </tr>
      </tbody>
    </table>
    <div v-if="detail" class="drawer">
      <h3>错误详情</h3>
      <p>{{ detail.method }} {{ detail.path }}</p>
      <p>用户：{{ detail.user_name || detail.user_id || '未登录' }}</p>
      <p>IP：{{ detail.ip || '-' }}</p>
      <p>客户端：{{ detail.client || '-' }}</p>
      <p>参数：{{ detail.params }}</p>
      <pre>{{ detail.stack }}</pre>
      <button class="ghost" @click="detail = null">关闭</button>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, onUnmounted, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'
import { includesText, inRange } from '../list'
import { formatTime } from '../session'

const list = ref([])
const selected = ref([])
const keyword = ref('')
const statusCode = ref('')
const level = ref('')
const start = ref('')
const end = ref('')
const summary = ref({})
const detail = ref(null)
const error = ref('')
let timer
const visible = computed(() => list.value.filter(row => {
  if (level.value && row.level !== level.value) return false
  if (!inRange(row.created_at, start.value, end.value)) return false
  return includesText(row.path, keyword.value) && (!statusCode.value || String(row.status_code) === statusCode.value)
}))
async function load() {
  try {
    list.value = (await api('/api/v1/error-logs')).data || []
    summary.value = (await api('/api/v1/error-logs/summary')).data || {}
  } catch (e) { error.value = e.message }
}
async function open(id) { detail.value = (await api('/api/v1/error-logs/' + id)).data }
onMounted(() => { load(); timer = setInterval(load, 5000) })
onUnmounted(() => clearInterval(timer))
</script>
