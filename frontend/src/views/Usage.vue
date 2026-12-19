<template>
  <section class="panel">
    <div class="filters">
      <input v-model="start" type="date" />
      <input v-model="end" type="date" />
      <select v-model="client"><option value="">全部终端</option><option value="pc">PC</option><option value="app">APP</option><option value="miniapp">企业微信小程序</option></select>
      <button class="ghost" @click="load">查询</button>
    </div>
    <div class="stats">
      <div class="stat"><div>去重使用人数</div><strong>{{ data.user_count || 0 }}</strong></div>
      <div class="stat"><div>登录次数</div><strong>{{ data.login_count || 0 }}</strong></div>
      <div class="stat"><div>启用账号数</div><strong>{{ data.enabled_accounts || 0 }}</strong></div>
    </div>
    <ListToolbar list="usage" :selected="selected" :rows="recent" label-key="operator_name" :fields="['result']" @done="load" />
    <h3>按终端</h3>
    <p v-for="(count, name) in data.by_client || {}" :key="name">{{ name }}：{{ count }}</p>
    <h3>每日使用人数</h3>
    <p v-for="row in data.daily || []" :key="row.date">{{ row.date }}：{{ row.user_count }}</p>
    <h3>最近登录与登出</h3>
    <table>
      <thead><tr><th></th><th>操作人</th><th>动作</th><th>终端</th><th>结果</th><th>时间</th></tr></thead>
      <tbody>
        <tr v-for="(row, index) in recent" :key="index">
          <td><input type="checkbox" :value="row.id" v-model="selected" /></td>
          <td>{{ row.operator_name }}</td>
          <td>{{ row.action }}</td>
          <td>{{ row.client }}</td>
          <td>{{ row.result }}</td>
          <td>{{ row.created_at }}</td>
        </tr>
      </tbody>
    </table>
    <p v-if="error" class="error">{{ error }}</p>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'

const start = ref('')
const end = ref('')
const client = ref('')
const data = ref({})
const selected = ref([])
const error = ref('')
const recent = computed(() => (data.value.recent || []).map((row, index) => ({ ...row, id: index + 1 })))

async function load() {
  const query = new URLSearchParams()
  if (start.value) query.set('start_date', start.value)
  if (end.value) query.set('end_date', end.value)
  if (client.value) query.set('client', client.value)
  try { data.value = (await api('/api/v1/usage-stats?' + query)).data || {} } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
