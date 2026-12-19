<template>
  <h2>角色管理</h2>
  <div class="row"><button class="primary" @click="open()">新建角色</button></div>
  <ListTools list-key="roles" :selected="selected" :batchable="false" @changed="load" />
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="rows" :columns="columns" selectable v-model="selected">
    <template #actions="{ row }">
      <button @click="open(row)">编辑</button>
      <button @click="setStatus(row, row.status === 'active' ? 'disable' : 'enable')">{{ row.status === 'active' ? '停用' : '启用' }}</button>
      <button v-if="!row.builtin" class="danger" @click="remove(row)">删除</button>
    </template>
  </DataTable>
  <div v-if="form" class="dialog-mask" @click.self="form = null">
    <div class="card" style="width:min(720px,96vw)">
      <h3>{{ form.id ? '编辑角色' : '新建角色' }}</h3>
      <div class="field"><label>角色编码 *</label><input v-model="form.code" :disabled="!!form.id || form.builtin" /></div>
      <div class="field"><label>角色名称 *</label><input v-model="form.name" /></div>
      <div class="field"><label>数据范围</label>
        <select v-model="form.data_scope">
          <option v-for="s in scopes" :key="s" :value="s">{{ SCOPE[s] || s }}</option>
        </select>
      </div>
      <div class="field"><label>权限</label>
        <div class="checks"><label v-for="p in permissions" :key="p"><input type="checkbox" :value="p" v-model="form.permissions" /> {{ p }}</label></div>
      </div>
      <div class="field"><label>菜单</label>
        <div class="checks"><label v-for="m in menus" :key="m"><input type="checkbox" :value="m" v-model="form.menus" /> {{ MENU[m] || m }}</label></div>
      </div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="save">保存</button><button @click="form = null">取消</button></div>
    </div>
  </div>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import ListTools from '../components/ListTools.vue'
import { AUDIT_COLUMNS } from '../components/table'
const SCOPE = { self: '本人', managed_projects: '负责的项目', department: '本部门', department_and_children: '本部门及下级', specified_departments: '指定部门', specified_projects: '指定项目', all: '全部' }
const MENU = { todos: '我的待办', timesheets: '工时列表', 'my-timesheets': '我的申报', approvals: '审批中心', statistics: '工时统计', reports: '报表中心', dashboards: '大屏配置', users: '用户管理', projects: '项目管理', roles: '角色管理', flows: '审批流程', notifications: '通知设置', 'audit-logs': '操作记录', usage: '使用统计', 'error-logs': '错误日志', monitor: '系统监控', storage: '文件存储' }
const rows = ref([]); const selected = ref([]); const permissions = ref([]); const menus = ref([]); const scopes = ref([])
const error = ref(''); const form = ref(null); const formError = ref('')
const columns = [
  { key: 'code', label: '编码' }, { key: 'name', label: '名称' },
  { key: 'data_scope', label: '数据范围', get: r => SCOPE[r.data_scope] || r.data_scope },
  { key: 'status', label: '状态', status: true }, { key: 'builtin', label: '内置', get: r => r.builtin ? '是' : '否' },
  ...AUDIT_COLUMNS
]
async function load() {
  selected.value = []
  try { rows.value = (await api('/api/v1/roles')).data } catch (e) { error.value = e.message }
}
function open(row) {
  formError.value = ''
  form.value = row
    ? { id: row.id, code: row.code, name: row.name, data_scope: row.data_scope, permissions: [...(row.permissions || [])], menus: [...(row.menus || [])], builtin: row.builtin }
    : { id: null, code: '', name: '', data_scope: 'self', permissions: [], menus: [], builtin: false }
}
async function save() {
  formError.value = ''
  if (!form.value.name.trim() || (!form.value.id && !form.value.code.trim())) { formError.value = '编码和名称必填'; return }
  try {
    await api(form.value.id ? '/api/v1/roles/' + form.value.id : '/api/v1/roles', { method: form.value.id ? 'PUT' : 'POST', body: JSON.stringify(form.value) })
    form.value = null; await load()
  } catch (e) { formError.value = e.message }
}
async function setStatus(row, action) {
  try { await api('/api/v1/roles/' + row.id + '/' + action, { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function remove(row) {
  if (!confirm('确认删除角色 ' + row.name + '？')) return
  try { await api('/api/v1/roles/' + row.id, { method: 'DELETE' }); await load() } catch (e) { error.value = e.message }
}
onMounted(async () => {
  await load()
  try { permissions.value = (await api('/api/v1/permissions')).data } catch {}
  try {
    const body = await api('/api/v1/data-scopes')
    scopes.value = Array.isArray(body.data) ? body.data.map(x => x.code || x) : Object.keys(SCOPE)
  } catch { scopes.value = Object.keys(SCOPE) }
  menus.value = Object.keys(MENU)
})
</script>
