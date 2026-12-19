<template>
  <section class="panel">
    <div class="filters">
      <input v-model="keyword" placeholder="名称或编号" />
      <select v-model="departmentId"><option value="">全部部门</option><option v-for="item in departments" :key="item.id" :value="item.id">{{ item.name }}</option></select>
      <select v-model="managerId"><option value="">全部负责人</option><option v-for="item in users" :key="item.id" :value="String(item.id)">{{ item.display }}</option></select>
      <select v-model="status"><option value="">全部状态</option><option value="active">进行中</option><option value="closed">已关闭</option></select>
      <button class="primary" @click="openCreate">新建项目</button>
    </div>
    <ListToolbar list="projects" :selected="selected" :rows="visible" label-key="name" :fields="['name', 'status']" @done="load" />
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th></th><th>项目编号</th><th>项目名称</th><th>所属部门</th><th>项目负责人</th><th>开始时间</th><th>结束时间</th><th>成员数</th><th>状态</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th><th></th></tr></thead>
      <tbody>
        <tr v-for="row in visible" :key="row.id">
          <td><input type="checkbox" :value="row.id" v-model="selected" /></td>
          <td>{{ row.code }}</td>
          <td>{{ row.name }}</td>
          <td>{{ row.department_name }}</td>
          <td>{{ (row.managers || []).map(item => item.display).join('、') }}</td>
          <td>{{ row.start_date }}</td>
          <td>{{ row.end_date }}</td>
          <td>{{ row.member_count }}</td>
          <td><span class="tag" :class="statusTag(row.status)">{{ statusText(row.status) }}</span></td>
          <td>{{ row.created_by_name }}</td>
          <td>{{ formatTime(row.created_at) }}</td>
          <td>{{ row.updated_by_name }}</td>
          <td>{{ formatTime(row.updated_at) }}</td>
          <td>
            <button class="ghost" @click="openEdit(row)">{{ row.status === 'closed' ? '查看' : '编辑' }}</button>
            <button v-if="row.status === 'active'" class="ghost" @click="close(row)">关闭</button>
            <button v-else class="ghost" @click="reopen(row)">重新开启</button>
          </td>
        </tr>
      </tbody>
    </table>

    <div v-if="drawer" class="mask" @click="drawer = false"></div>
    <div v-if="drawer" class="drawer">
      <h3>{{ form.id ? '编辑项目' : '新建项目' }}</h3>
      <label>项目编号</label>
      <input :value="form.code || '保存后由系统自动生成'" disabled />
      <p class="muted">项目编号由系统自动生成并保证唯一，不能手工填写或修改。</p>
      <label>项目名称</label><input v-model="form.name" :disabled="readonly" />
      <label>所属部门</label>
      <select v-model="form.department_id" :disabled="readonly">
        <option v-for="item in departments" :key="item.id" :value="item.id">{{ item.name }}</option>
      </select>
      <label>项目负责人</label>
      <select multiple v-model="form.manager_ids" :disabled="readonly">
        <option v-for="item in users" :key="item.id" :value="item.id">{{ item.display }}</option>
      </select>
      <p>{{ selectedManagers }}</p>
      <label>项目成员</label>
      <select multiple v-model="form.member_ids" :disabled="readonly">
        <option v-for="item in users" :key="item.id" :value="item.id">{{ item.display }}</option>
      </select>
      <label>开始时间</label><input v-model="form.start_date" type="date" :disabled="readonly" />
      <label>结束时间</label><input v-model="form.end_date" type="date" :disabled="readonly" />
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row">
        <button v-if="!readonly" class="primary" @click="save">保存</button>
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
import { formatTime, statusTag, statusText } from '../session'

const list = ref([])
const departments = ref([])
const users = ref([])
const selected = ref([])
const keyword = ref('')
const departmentId = ref('')
const managerId = ref('')
const status = ref('')
const error = ref('')
const formError = ref('')
const drawer = ref(false)
const form = reactive({ id: null, code: '', name: '', department_id: '', manager_ids: [], member_ids: [], start_date: '', end_date: '', status: 'active' })
const readonly = computed(() => form.status === 'closed')
const visible = computed(() => list.value.filter(row => {
  if (status.value && row.status !== status.value) return false
  if (departmentId.value && String(row.department_id) !== String(departmentId.value)) return false
  if (managerId.value && !(row.managers || []).some(item => String(item.id) === String(managerId.value))) return false
  return includesText(row.name + row.code, keyword.value)
}))
const selectedManagers = computed(() => users.value.filter(item => form.manager_ids.map(String).includes(String(item.id))).map(item => item.display).join('、'))

async function load() {
  error.value = ''
  try {
    list.value = await rows('/api/v1/projects')
    departments.value = (await api('/api/v1/departments')).data || []
    users.value = (await api('/api/v1/directory/users')).data || []
  } catch (e) { error.value = e.message }
}
function openCreate() {
  Object.assign(form, { id: null, code: '', name: '', department_id: departments.value[0]?.id || '', manager_ids: [], member_ids: [], start_date: '', end_date: '', status: 'active' })
  formError.value = ''
  drawer.value = true
}
function openEdit(row) {
  Object.assign(form, {
    id: row.id, code: row.code, name: row.name, department_id: row.department_id,
    manager_ids: (row.managers || []).map(item => item.id),
    member_ids: (row.members || []).map(item => item.id),
    start_date: row.start_date, end_date: row.end_date, status: row.status
  })
  formError.value = ''
  drawer.value = true
}
async function save() {
  formError.value = ''
  if (!form.manager_ids.length) { formError.value = '请选择项目负责人'; return }
  const payload = { ...form, manager_ids: form.manager_ids.map(Number), member_ids: form.member_ids.map(Number) }
  delete payload.code
  try {
    if (form.id) await api('/api/v1/projects/' + form.id, { method: 'PUT', body: JSON.stringify(payload) })
    else await api('/api/v1/projects', { method: 'POST', body: JSON.stringify(payload) })
    drawer.value = false
    await load()
  } catch (e) { formError.value = e.message }
}
async function close(row) {
  if (!confirm('关闭后不能再对该项目新增工时，确认关闭？')) return
  try { await api('/api/v1/projects/' + row.id + '/close', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function reopen(row) {
  try { await api('/api/v1/projects/' + row.id + '/reopen', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
