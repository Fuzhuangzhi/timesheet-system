<template>
  <h2>租户管理</h2>
  <p class="muted">由平台侧开通、停用租户。同一租户内登录账号只管理本租户的用户、角色、项目和配置，不跨租户。</p>
  <div class="row">
    <input v-model="q.keyword" placeholder="租户名称或租户标识" />
    <select v-model="q.status"><option value="">全部状态</option><option value="active">已开通</option><option value="disabled">已停用</option></select>
    <button @click="applied = { ...q }">查询</button>
    <button class="primary" style="margin-left:auto" @click="openForm = true">开通租户</button>
  </div>
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="filtered" :columns="columns">
    <template #actions="{ row }">
      <button v-if="row.status === 'active'" @click="setStatus(row, 'disable')">停用</button>
      <button v-else @click="setStatus(row, 'enable')">重新开通</button>
    </template>
  </DataTable>
  <div v-if="openForm" class="dialog-mask" @click.self="openForm = false">
    <div class="card">
      <h3>开通租户</h3>
      <div class="field"><label>租户标识 *</label><input v-model="form.code" /></div>
      <div class="field"><label>租户名称 *</label><input v-model="form.name" /></div>
      <div class="field"><label>初始管理员账号</label><input v-model="form.admin_login" /></div>
      <div class="field"><label>初始管理员密码 *</label><input v-model="form.admin_password" type="password" /></div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="create">开通</button><button @click="openForm = false">取消</button></div>
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS, matchText } from '../components/table'
const rows = ref([]); const error = ref(''); const formError = ref(''); const openForm = ref(false)
const q = reactive({ keyword: '', status: '' })
const applied = ref({ keyword: '', status: '' })
const form = reactive({ code: '', name: '', admin_login: 'admin', admin_password: '' })
const columns = [
  { key: 'name', label: '租户名称' }, { key: 'code', label: '租户标识' },
  { key: 'status', label: '状态', get: r => r.status === 'active' ? '已开通' : '已停用' },
  { key: 'opened_at', label: '开通时间', time: true },
  ...AUDIT_COLUMNS
]
const filtered = computed(() => rows.value.filter(r =>
  (!applied.value.keyword || matchText(r.name, applied.value.keyword) || matchText(r.code, applied.value.keyword)) &&
  (!applied.value.status || r.status === applied.value.status)))
async function load() { try { rows.value = (await api('/api/v1/platform/tenants')).data } catch (e) { error.value = e.message } }
async function create() {
  formError.value = ''
  if (!form.code.trim() || !form.name.trim() || !form.admin_password) { formError.value = '租户标识、名称和初始管理员密码必填'; return }
  try { await api('/api/v1/platform/tenants', { method: 'POST', body: JSON.stringify(form) }); form.code = ''; form.name = ''; form.admin_password = ''; openForm.value = false; await load() } catch (e) { formError.value = e.message }
}
async function setStatus(row, action) {
  try { await api('/api/v1/platform/tenants/' + row.id + '/' + action, { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
