<template>
  <h2>项目管理</h2>
  <div class="row">
    <input v-model="f.keyword" placeholder="项目名称或编号" />
    <select v-model="f.status"><option value="">全部状态</option><option value="active">进行中</option><option value="closed">已关闭</option></select>
    <input v-model="f.manager" placeholder="项目负责人" />
    <input v-model="f.created_by" placeholder="创建人" />
    <button class="primary" @click="open()">新建项目</button>
  </div>
  <p class="muted">查询条件为产品侧建议，不是 George 逐项确认的。</p>
  <ListTools list-key="projects" :selected="selected" :batch-fields="[{ key: 'name', label: '项目名称' }, { key: 'status', label: '状态', options: [{ value: 'active', label: '进行中' }, { value: 'closed', label: '已关闭' }] }]" @changed="load" />
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="filtered" :columns="columns" selectable v-model="selected">
    <template #cell-status="{ row }">{{ row.status === 'closed' ? '已关闭' : '进行中' }}</template>
    <template #actions="{ row }">
      <button @click="open(row)">编辑</button>
      <button @click="members(row)">成员</button>
      <button v-if="row.status !== 'closed'" @click="act(row, 'close')">关闭</button>
      <button v-else @click="act(row, 'reopen')">重新开启</button>
    </template>
  </DataTable>
  <div v-if="form" class="dialog-mask" @click.self="form = null">
    <div class="card" style="width:min(560px,96vw)">
      <h3>{{ form.id ? '编辑项目' : '新建项目' }}</h3>
      <div class="field"><label>项目编号</label><input :value="form.code || '保存后由系统自动生成'" disabled /></div>
      <div class="field"><label>项目名称 *</label><input v-model="form.name" /></div>
      <div class="field"><label>所属部门</label>
        <select v-model="form.department_id"><option value="">不指定</option><option v-for="d in departments" :key="d.id" :value="d.id">{{ d.name }}</option></select>
      </div>
      <div class="field"><label>项目负责人（可多选，显示昵称 / 登录账号）</label>
        <div class="checks"><label v-for="u in users" :key="u.id"><input type="checkbox" :value="u.id" v-model="form.manager_ids" /> {{ display(u) }}</label></div>
      </div>
      <div class="row">
        <div class="field"><label>开始时间</label><input type="date" v-model="form.start_date" /></div>
        <div class="field"><label>结束时间</label><input type="date" v-model="form.end_date" /></div>
      </div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="save">保存</button><button @click="form = null">取消</button></div>
    </div>
  </div>
  <div v-if="memberForm" class="dialog-mask" @click.self="memberForm = null">
    <div class="card" style="width:min(560px,96vw)">
      <h3>项目成员：{{ memberForm.name }}</h3>
      <div class="checks"><label v-for="u in users" :key="u.id"><input type="checkbox" :value="u.id" v-model="memberForm.member_ids" /> {{ display(u) }}</label></div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="saveMembers">保存</button><button @click="memberForm = null">取消</button></div>
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import ListTools from '../components/ListTools.vue'
import { AUDIT_COLUMNS, loadAll, matchText } from '../components/table'
const rows = ref([]); const selected = ref([]); const users = ref([]); const departments = ref([])
const error = ref(''); const form = ref(null); const formError = ref(''); const memberForm = ref(null)
const f = reactive({ keyword: '', status: '', manager: '', created_by: '' })
const display = u => (u.nickname || u.name) + ' / ' + u.login_name
const names = list => (list || []).map(u => u.display || ((u.nickname || u.name) + ' / ' + u.login_name)).join('、')
const columns = [
  { key: 'code', label: '项目编号' },
  { key: 'name', label: '项目名称' },
  { key: 'department_name', label: '所属部门' },
  { key: 'managers', label: '项目负责人', get: r => names(r.managers) },
  { key: 'member_count', label: '成员数' },
  { key: 'start_date', label: '开始时间' },
  { key: 'end_date', label: '结束时间' },
  { key: 'status', label: '状态' },
  ...AUDIT_COLUMNS
]
const filtered = computed(() => rows.value.filter(r =>
  (matchText(r.name, f.keyword) || matchText(r.code, f.keyword)) && (!f.status || r.status === f.status) &&
  matchText(names(r.managers), f.manager) && matchText(r.created_by_name, f.created_by)))
async function load() {
  error.value = ''; selected.value = []
  try { rows.value = await loadAll(api, '/api/v1/projects') } catch (e) { error.value = e.message }
}
function open(row) {
  formError.value = ''
  form.value = row
    ? { id: row.id, code: row.code, name: row.name, department_id: row.department_id || '', manager_ids: (row.managers || []).map(m => m.id), start_date: row.start_date || '', end_date: row.end_date || '' }
    : { id: null, code: '', name: '', department_id: '', manager_ids: [], start_date: '', end_date: '' }
}
async function save() {
  formError.value = ''
  if (!form.value.name.trim()) { formError.value = '项目名称必填'; return }
  if (form.value.start_date && form.value.end_date && form.value.end_date < form.value.start_date) { formError.value = '结束时间不能早于开始时间'; return }
  const body = { name: form.value.name, department_id: form.value.department_id || null, manager_ids: form.value.manager_ids, start_date: form.value.start_date || null, end_date: form.value.end_date || null }
  try {
    await api(form.value.id ? '/api/v1/projects/' + form.value.id : '/api/v1/projects', { method: form.value.id ? 'PUT' : 'POST', body: JSON.stringify(body) })
    form.value = null
    await load()
  } catch (e) { formError.value = e.message }
}
function members(row) { formError.value = ''; memberForm.value = { id: row.id, name: row.name, member_ids: (row.members || []).map(m => m.id) } }
async function saveMembers() {
  try { await api('/api/v1/projects/' + memberForm.value.id + '/members', { method: 'PUT', body: JSON.stringify({ member_ids: memberForm.value.member_ids }) }); memberForm.value = null; await load() } catch (e) { formError.value = e.message }
}
async function act(row, action) {
  try { await api('/api/v1/projects/' + row.id + '/' + action, { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
onMounted(async () => {
  await load()
  try { users.value = await loadAll(api, '/api/v1/admin/users') } catch {}
  try { departments.value = (await api('/api/v1/departments')).data } catch {}
})
</script>
