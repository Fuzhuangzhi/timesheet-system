<template>
  <section class="panel">
    <div class="filters">
      <input v-model="keyword" placeholder="姓名、昵称或登录账号" />
      <select v-model="departmentId"><option value="">全部部门</option><option v-for="item in departments" :key="item.id" :value="String(item.id)">{{ item.name }}</option></select>
      <select v-model="roleId"><option value="">全部角色</option><option v-for="item in roles" :key="item.id" :value="String(item.id)">{{ item.name }}</option></select>
      <select v-model="status"><option value="">全部状态</option><option value="active">启用</option><option value="disabled">已停用</option><option value="must_change">首次登录需改密码</option></select>
      <button class="primary" @click="openCreate">新增用户</button>
      <input v-model="deptName" placeholder="新部门名称" />
      <button class="ghost" @click="addDepartment">新增部门</button>
    </div>
    <ListToolbar list="users" :selected="selected" :rows="visible" label-key="login_name" :fields="['name', 'nickname', 'status']" @done="load" />
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th></th><th>姓名</th><th>昵称</th><th>工号</th><th>登录账号</th><th>部门</th><th>角色</th><th>状态</th><th>最近登录</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th><th></th></tr></thead>
      <tbody>
        <tr v-for="row in visible" :key="row.id">
          <td><input type="checkbox" :value="row.id" v-model="selected" /></td>
          <td>{{ row.name }}</td>
          <td>{{ row.nickname }}</td>
          <td>{{ row.employee_no }}</td>
          <td>{{ row.login_name }}</td>
          <td>{{ deptNameOf(row.department_id) }}</td>
          <td>{{ roleNames(row.role_ids) }}</td>
          <td>{{ statusTextOf(row) }}</td>
          <td>{{ formatTime(row.last_login_at) }}</td>
          <td>{{ row.created_by_name }}</td>
          <td>{{ formatTime(row.created_at) }}</td>
          <td>{{ row.updated_by_name }}</td>
          <td>{{ formatTime(row.updated_at) }}</td>
          <td>
            <button class="ghost" @click="openEdit(row)">编辑</button>
            <button class="ghost" @click="toggle(row)">{{ row.status === 'disabled' ? '启用' : '停用' }}</button>
          </td>
        </tr>
      </tbody>
    </table>
    <div v-if="drawer" class="mask" @click="drawer = false"></div>
    <div v-if="drawer" class="drawer">
      <h3>{{ form.id ? '编辑用户' : '新增用户' }}</h3>
      <label>登录账号</label><input v-model="form.login_name" :disabled="Boolean(form.id)" />
      <label>姓名</label><input v-model="form.name" />
      <label>昵称</label><input v-model="form.nickname" />
      <label>工号</label><input v-model="form.employee_no" />
      <label>部门</label>
      <select v-model="form.department_id"><option v-for="item in departments" :key="item.id" :value="item.id">{{ item.name }}</option></select>
      <label>邮箱</label><input v-model="form.email" />
      <label>手机号</label><input v-model="form.phone" />
      <label>微信 OpenID</label><input v-model="form.wechat_openid" />
      <label>企业微信账号</label><input v-model="form.wecom_userid" />
      <p class="muted">绑定情况：手机号 {{ form.phone ? '已绑定' : '未绑定' }}，微信 {{ form.wechat_openid ? '已绑定' : '未绑定' }}，企业微信 {{ form.wecom_userid ? '已绑定' : '未绑定' }}。飞书绑定本次未接入真实通道。</p>
      <label>角色</label>
      <select multiple v-model="form.role_ids"><option v-for="item in roles" :key="item.id" :value="item.id">{{ item.name }}</option></select>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row">
        <button class="primary" @click="save">保存</button>
        <button v-if="form.id" class="ghost" @click="resetPassword">重置密码</button>
        <button v-if="form.id" class="ghost" @click="unlock">解锁</button>
        <button class="ghost" @click="drawer = false">关闭</button>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'
import { includesText, rows } from '../list'
import { formatTime } from '../session'

const list = ref([])
const departments = ref([])
const roles = ref([])
const selected = ref([])
const keyword = ref('')
const departmentId = ref('')
const roleId = ref('')
const status = ref('')
const deptName = ref('')
const error = ref('')
const formError = ref('')
const drawer = ref(false)
const form = reactive({ id: null, login_name: '', name: '', nickname: '', employee_no: '', department_id: '', email: '', phone: '', wechat_openid: '', wecom_userid: '', role_ids: [] })
const visible = computed(() => list.value.filter(row => {
  if (status.value === 'must_change' && !row.must_change_password) return false
  if (status.value && status.value !== 'must_change' && row.status !== status.value) return false
  if (departmentId.value && String(row.department_id) !== departmentId.value) return false
  if (roleId.value && !(row.role_ids || []).map(String).includes(roleId.value)) return false
  return includesText([row.name, row.nickname, row.login_name, row.employee_no].join(' '), keyword.value)
}))

function deptNameOf(id) { return departments.value.find(item => item.id === id)?.name || '' }
function roleNames(ids) { return roles.value.filter(item => (ids || []).includes(item.id)).map(item => item.name).join('、') }
function statusTextOf(row) {
  const parts = [row.status === 'disabled' ? '已停用' : '启用']
  if (row.must_change_password) parts.push('首次登录需改密码')
  if (row.locked) parts.push('已锁定')
  return parts.join(' / ')
}

async function load() {
  error.value = ''
  try {
    list.value = await rows('/api/v1/admin/users')
    departments.value = (await api('/api/v1/departments')).data || []
    roles.value = (await api('/api/v1/roles')).data || []
  } catch (e) { error.value = e.message }
}
function openCreate() {
  Object.assign(form, { id: null, login_name: '', name: '', nickname: '', employee_no: '', department_id: departments.value[0]?.id || '', email: '', phone: '', wechat_openid: '', wecom_userid: '', role_ids: [] })
  drawer.value = true
}
function openEdit(row) {
  Object.assign(form, { ...row, role_ids: [...(row.role_ids || [])] })
  drawer.value = true
}
async function save() {
  formError.value = ''
  try {
    const payload = { ...form, role_ids: form.role_ids.map(Number) }
    if (form.id) await api('/api/v1/admin/users/' + form.id, { method: 'PUT', body: JSON.stringify(payload) })
    else await api('/api/v1/admin/users', { method: 'POST', body: JSON.stringify(payload) })
    if (form.id) await api('/api/v1/admin/users/' + form.id + '/bindings', { method: 'PUT', body: JSON.stringify({ phone: form.phone, wechat_openid: form.wechat_openid, wecom_userid: form.wecom_userid }) })
    drawer.value = false
    await load()
  } catch (e) { formError.value = e.message }
}
async function toggle(row) {
  const action = row.status === 'disabled' ? 'enable' : 'disable'
  if (action === 'disable' && !confirm('停用后该用户不能登录，历史记录保留。确认停用？')) return
  try { await api('/api/v1/admin/users/' + row.id + '/' + action, { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function resetPassword() {
  try { await api('/api/v1/admin/users/' + form.id + '/reset-password', { method: 'POST', body: JSON.stringify({}) }); formError.value = '密码已重置' } catch (e) { formError.value = e.message }
}
async function unlock() {
  try { await api('/api/v1/admin/users/' + form.id + '/unlock', { method: 'POST' }); formError.value = '已解锁' } catch (e) { formError.value = e.message }
}
async function addDepartment() {
  try { await api('/api/v1/departments', { method: 'POST', body: JSON.stringify({ name: deptName.value }) }); deptName.value = ''; await load() } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
