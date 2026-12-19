<template>
  <h2>使用统计</h2>
  <div class="row">
    <input type="date" v-model="from" /><span>至</span><input type="date" v-model="to" />
    <select v-model="client"><option value="">全部终端</option><option value="pc">PC</option><option value="app">APP</option><option value="wecom">企业微信小程序</option></select>
    <button @click="load">查询</button>
  </div>
  <p v-if="error" class="error">{{ error }}</p>
  <div class="row">
    <div class="card"><div class="muted">当前在线人数</div><strong>-</strong><div class="muted">未采集在线状态</div></div>
    <div class="card"><div class="muted">今日使用人数</div><strong>{{ data.today_users ?? '-' }}</strong></div>
    <div class="card"><div class="muted">近 7 天使用人数</div><strong>{{ data.week_users ?? '-' }}</strong></div>
    <div class="card"><div class="muted">近 7 天登录次数</div><strong>{{ data.login_count ?? '-' }}</strong></div>
    <div class="card"><div class="muted">启用账号数</div><strong>-</strong></div>
  </div>
  <h3>每日使用人数</h3>
  <div class="row" style="align-items:flex-end;gap:12px">
    <div v-for="d in data.daily || []" :key="d.date" style="text-align:center">
      <div>{{ d.users }}</div>
      <div :style="{ width: '28px', height: (d.users * 8) + 'px', background: '#2F80ED' }"></div>
      <div class="muted">{{ d.date.slice(5) }}</div>
    </div>
    <span v-if="!(data.daily || []).length" class="muted">该范围内没有登录记录</span>
  </div>
  <h3>按终端统计使用人数</h3>
  <DataTable :rows="data.clients || []" :columns="clientColumns" />
  <h3>最近登录与登出</h3>
  <DataTable :rows="data.records || []" :columns="recordColumns" />
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS } from '../components/table'
const from = ref(''); const to = ref(''); const client = ref(''); const data = ref({}); const error = ref('')
const CLIENT = { pc: 'PC', app: 'APP', wecom: '企业微信小程序', unknown: '未记录' }
const ACTION = { login: '登录', logout: '登出', login_failed: '登录失败' }
const clientColumns = [
  { key: 'client', label: '终端', get: r => CLIENT[r.client] || r.client },
  { key: 'users', label: '使用人数' },
  { key: 'logins', label: '登录次数' }
]
const recordColumns = [
  { key: 'created_at', label: '时间', time: true },
  { key: 'operator_name', label: '用户' },
  { key: 'client', label: '终端', get: r => CLIENT[r.client] || r.client },
  { key: 'action', label: '动作', get: r => ACTION[r.action] || r.action },
  { key: 'login_method', label: '方式' },
  { key: 'result', label: '结果', get: r => r.result === 'failure' ? '失败' : '成功' },
  ...AUDIT_COLUMNS
]
async function load() {
  const q = new URLSearchParams()
  if (from.value) q.set('start_date', from.value)
  if (to.value) q.set('end_date', to.value)
  if (client.value) q.set('client', client.value)
  try { data.value = (await api('/api/v1/usage-stats?' + q)).data } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
