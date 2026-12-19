<template>
  <h2>用户与部门</h2>
  <div class="tabs">
    <button :class="{ active: tab === 'users' }" @click="tab = 'users'">用户管理</button>
    <button :class="{ active: tab === 'departments' }" @click="tab = 'departments'">部门</button>
  </div>
  <template v-if="tab === 'users'">
    <div class="row">
      <input v-model="f.keyword" placeholder="姓名、昵称、登录账号" />
      <select v-model="f.status"><option value="">全部状态</option><option value="active">启用</option><option value="disabled">停用</option></select>
      <input v-model="f.dept" placeholder="部门" />
      <button class="primary" @click="open()">新建用户</button>
    </div>
    <ListTools list-key="users" :selected="selected" :batch-fields="[{ key: 'status', label: '状态', options: [{ value: 'active', label: '启用' }, { value: 'disabled', label: '停用' }] }, { key: 'nickname', label: '昵称' }]" @changed="loadUsers" />
    <p v-if="error" class="error">{{ error }}</p>
    <DataTable :rows="filteredUsers" :columns="userColumns" selectable v-model="selected">
      <template #actions="{ row }">
        <button @click="open(row)">编辑</button>
        <button @click="act(row, row.status === 'active' ? 'disable' : 'enable')">{{ row.status === 'active' ? '停用' : '启用' }}</button>
        <button @click="resetPwd(row)">重置密码</button>
        <button v-if="row.locked" @click="act(row, 'unlock')">解锁</button>
      </template>
    </DataTable>
  </template>
  <template v-else>
    <div class="row"><button class="primary" @click="openDept()">新建部门</button></div>
    <p v-if="error" class="error">{{ error }}</p>
    <DataTable :rows="departments" :columns="deptColumns">
      <template #actions="{ row }"><button @click="openDept(row)">编辑</button></template>
    </DataTable>
  </template>

  <div v-if="form" class="dialog-mask" @click.self="form = null">
    <div class="card" style="width:min(560px,96vw)">
      <h3>{{ form.id ? '编辑用户' : '新建用户' }}</h3>
      <div class="field"><label>登录账号 *</label><input v-model="form.login_name" :disabled="!!form.id" /></div>
      <div class="field" v-if="!form.id"><label>初始密码</label><input v-model="form.password" placeholder="默认 User@1234" /></div>
      <div class="field"><label>姓名 *</label><input v-model="form.name" /></div>
      <div class="field"><label>昵称</label><input v-model="form.nickname" /></div>
      <div class="field"><label>工号</label><input v-model="form.employee_no" /></div>
      <div class="field"><label>部门</label><select v-model="form.department_id"><option value="">不指定</option><option v-for="d in departments" :key="d.id" :value="d.id">{{ d.name }}</option></select></div>
      <div class="field"><label>手机号</label><input v-model="form.phone" /></div>
      <div class="field"><label>邮箱</label><input v-model="form.email" /></div>
      <div class="field"><label>角色</label>
        <div class="checks"><label v-for="r in roles" :key="r.id"><input type="checkbox" :value="r.id" v-model="form.role_ids" /> {{ r.name }}</label></div>
      </div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="save">保存</button><button @click="form = null">取消</button></div>
    </div>
  </div>
  <div v-if="deptForm" class="dialog-mask" @click.self="deptForm = null">
    <div class="card">
      <h3>{{ deptForm.id ? '编辑部门' : '新建部门' }}</h3>
      <div class="field"><label>部门名称 *</label><input v-model="deptForm.name" /></div>
      <div class="field"><label>上级部门</label><select v-model="deptForm.parent_id"><option value="">无</option><option v-for="d in departments" :key="d.id" :value="d.id">{{ d.name }}</option></select></div>
      <div class="field"><label>部门负责人</label><select v-model="deptForm.leader_id"><option value="">不指定</option><option v-for="u in users" :key="u.id" :value="u.id">{{ u.nickname || u.name }} / {{ u.login_name }}</option></select></div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="saveDept">保存</button><button @click="deptForm = null">取消</button></div>
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import ListTools from '../components/ListTools.vue'
import { AUDIT_COLUMNS, loadAll, matchText } from '../components/table'
const tab = ref('users'); const users = ref([]); const departments = ref([]); const roles = ref([])
const selected = ref([]); const error = ref(''); const form = ref(null); const deptForm = ref(null); const formError = ref('')
const f = reactive({ keyword: '', status: '', dept: '' })
const userColumns = [
  { key: 'login_name', label: '登录账号' }, { key: 'name', label: '姓名' }, { key: 'nickname', label: '昵称' },
  { key: 'employee_no', label: '工号' }, { key: 'department_name', label: '部门', get: r => deptName(r.department_id) },
  { key: 'phone', label: '手机号' }, { key: 'email', label: '邮箱' },
  { key: 'roles', label: '角色', get: r => (r.role_ids || []).map(id => roles.value.find(x => x.id === id)?.name).filter(Boolean).join('、') },
  { key: 'status', label: '状态', status: true }, { key: 'locked', label: '锁定', get: r => r.locked ? '已锁定' : '' },
  ...AUDIT_COLUMNS
]
const deptColumns = [
  { key: 'name', label: '部门名称' }, { key: 'parent_id', label: '上级', get: r => deptName(r.parent_id) },
  { key: 'leader_id', label: '负责人', get: r => userName(r.leader_id) }, ...AUDIT_COLUMNS.filter(c => c.key.includes('created') || c.key.includes('updated')).slice(0, 4)
]
const filteredUsers = computed(() => users.value.filter(u =>
  (matchText(u.name, f.keyword) || matchText(u.nickname, f.keyword) || matchText(u.login_name, f.keyword)) &&
  (!f.status || u.status === f.status) && matchText(deptName(u.department_id), f.dept)))
function deptName(id) { return departments.value.find(d => d.id === id)?.name || '' }
function userName(id) { const u = users.value.find(x => x.id === id); return u ? ((u.nickname || u.name) + ' / ' + u.login_name) : '' }
async function loadUsers() { selected.value = []; try { users.value = await loadAll(api, '/api/v1/admin/users') } catch (e) { error.value = e.message } }
async function loadDepts() { try { departments.value = (await api('/api/v1/departments')).data } catch (e) { error.value = e.message } }
function open(row) {
  formError.value = ''
  form.value = row
    ? { id: row.id, login_name: row.login_name, name: row.name, nickname: row.nickname || '', employee_no: row.employee_no || '', department_id: row.department_id || '', phone: row.phone || '', email: row.email || '', role_ids: [...(row.role_ids || [])], password: '' }
    : { id: null, login_name: '', name: '', nickname: '', employee_no: '', department_id: '', phone: '', email: '', role_ids: [], password: '' }
}
async function save() {
  formError.value = ''
  if (!form.value.login_name && !form.value.id) { formError.value = '登录账号必填'; return }
  if (!form.value.name.trim()) { formError.value = '姓名必填'; return }
  const body = { ...form.value, department_id: form.value.department_id || null }
  try {
    await api(form.value.id ? '/api/v1/admin/users/' + form.value.id : '/api/v1/admin/users', { method: form.value.id ? 'PUT' : 'POST', body: JSON.stringify(body) })
    form.value = null; await loadUsers()
  } catch (e) { formError.value = e.message }
}
async function act(row, action) {
  try { await api('/api/v1/admin/users/' + row.id + '/' + action, { method: 'POST' }); await loadUsers() } catch (e) { error.value = e.message }
}
async function resetPwd(row) {
  const password = prompt('请输入新密码', 'Admin@123')
  if (!password) return
  try { await api('/api/v1/admin/users/' + row.id + '/reset-password', { method: 'POST', body: JSON.stringify({ password }) }) } catch (e) { error.value = e.message }
}
function openDept(row) {
  formError.value = ''
  deptForm.value = row ? { id: row.id, name: row.name, parent_id: row.parent_id || '', leader_id: row.leader_id || '' } : { id: null, name: '', parent_id: '', leader_id: '' }
}
async function saveDept() {
  formError.value = ''
  if (!deptForm.value.name.trim()) { formError.value = '部门名称必填'; return }
  const body = { name: deptForm.value.name, parent_id: deptForm.value.parent_id || null, leader_id: deptForm.value.leader_id || null }
  try {
    await api(deptForm.value.id ? '/api/v1/departments/' + deptForm.value.id : '/api/v1/departments', { method: deptForm.value.id ? 'PUT' : 'POST', body: JSON.stringify(body) })
    deptForm.value = null; await loadDepts()
  } catch (e) { formError.value = e.message }
}
onMounted(async () => {
  await Promise.all([loadUsers(), loadDepts()])
  try { roles.value = (await api('/api/v1/roles')).data } catch {}
})
</script>
