<template>
  <section class="panel split">
    <div>
      <button class="primary" @click="create">新建角色</button>
      <ListToolbar list="roles" :selected="selected" :rows="roles" label-key="name" :fields="['name', 'status']" @done="load" />
      <div class="side-list">
        <button v-for="role in roles" :key="role.id" :class="{ active: current?.id === role.id }" @click="select(role)">
          <input type="checkbox" :value="role.id" v-model="selected" @click.stop />
          {{ role.name }} <span v-if="role.builtin" class="tag gray">内置</span>
          <div class="muted">{{ role.created_by_name }} {{ role.created_at }}</div>
          <div class="muted">{{ role.updated_by_name }} {{ role.updated_at }}</div>
        </button>
      </div>
    </div>
    <div v-if="current">
      <label>角色名称</label><input v-model="current.name" />
      <label>角色编码</label><input v-model="current.code" :disabled="Boolean(current.id)" />
      <label>数据可见范围</label>
      <select v-model="current.data_scope">
        <option value="self">仅本人</option>
        <option value="managed_projects">负责的项目</option>
        <option value="department">本部门</option>
        <option value="department_and_children">本部门及下级部门</option>
        <option value="specified_departments">指定部门</option>
        <option value="all">全部</option>
      </select>
      <div v-if="current.data_scope === 'specified_departments'">
        <label>指定部门</label>
        <select multiple v-model="current.data_scope_values"><option v-for="item in departments" :key="item.id" :value="item.id">{{ item.name }}</option></select>
      </div>
      <h3>菜单可见</h3>
      <label v-for="menu in menus" :key="menu"><input type="checkbox" :value="menu" v-model="current.menus" /> {{ menu }}</label>
      <h3>操作权限</h3>
      <label v-for="item in permissions" :key="item"><input type="checkbox" :value="item" v-model="current.permissions" /> {{ item }}</label>
      <h3>权限预览</h3>
      <p>该角色可查看 {{ scopeText(current.data_scope) }} 的数据，可使用 {{ (current.menus || []).length }} 个菜单、{{ (current.permissions || []).length }} 项操作。</p>
      <h3>该角色下的用户</h3>
      <p v-if="!(current.users || []).length" class="muted">还没有用户使用这个角色。</p>
      <ul><li v-for="item in current.users || []" :key="item.id">{{ item.nickname || item.name }} / {{ item.login_name }}</li></ul>
      <p v-if="error" class="error">{{ error }}</p>
      <div class="row">
        <button class="primary" @click="save">保存</button>
        <button v-if="current.id" class="ghost" @click="copy">复制角色</button>
        <button class="ghost" @click="toggle">{{ current.status === 'disabled' ? '启用' : '停用' }}</button>
        <button class="danger" @click="remove">删除</button>
      </div>
    </div>
  </section>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'

const roles = ref([])
const departments = ref([])
const permissions = ref([])
const menus = ['todos', 'timesheets', 'my-timesheets', 'approvals', 'statistics', 'reports', 'dashboards', 'users', 'projects', 'roles', 'flows', 'notifications', 'audit-logs', 'usage', 'error-logs', 'monitor', 'storage']
const current = ref(null)
const selected = ref([])
const error = ref('')

function scopeText(value) {
  return ({ self: '仅本人', managed_projects: '负责的项目', department: '本部门', department_and_children: '本部门及下级部门', specified_departments: '指定部门', all: '全部' })[value] || value
}
async function load() {
  roles.value = (await api('/api/v1/roles')).data || []
  departments.value = (await api('/api/v1/departments')).data || []
  permissions.value = (await api('/api/v1/permissions')).data || []
  if (!current.value && roles.value.length) select(roles.value[0])
}
function select(role) {
  current.value = { ...role, menus: [...(role.menus || [])], permissions: [...(role.permissions || [])], data_scope_values: [...(role.data_scope_values || [])] }
}
function create() {
  current.value = { name: '', code: '', data_scope: 'self', data_scope_values: [], menus: ['todos'], permissions: ['todo.view'], status: 'active', users: [] }
}
function copy() {
  current.value = {
    ...current.value,
    id: null,
    builtin: false,
    name: (current.value.name || '') + ' 副本',
    code: (current.value.code || 'role') + '_copy',
    users: []
  }
}
async function save() {
  error.value = ''
  try {
    const payload = { ...current.value, data_scope_values: (current.value.data_scope_values || []).map(Number) }
    if (current.value.id) await api('/api/v1/roles/' + current.value.id, { method: 'PUT', body: JSON.stringify(payload) })
    else await api('/api/v1/roles', { method: 'POST', body: JSON.stringify(payload) })
    await load()
  } catch (e) { error.value = e.message }
}
async function toggle() {
  const action = current.value.status === 'disabled' ? 'enable' : 'disable'
  try { await api('/api/v1/roles/' + current.value.id + '/' + action, { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function remove() {
  if (!confirm('确认删除该角色？已被用户使用的角色不能删除。')) return
  try { await api('/api/v1/roles/' + current.value.id, { method: 'DELETE' }); current.value = null; await load() } catch (e) { error.value = e.message }
}
onMounted(() => load().catch(e => { error.value = e.message }))
</script>
