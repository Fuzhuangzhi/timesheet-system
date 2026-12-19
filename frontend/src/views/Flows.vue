<template>
  <h2>审批流程配置</h2>
  <div class="row"><button class="primary" @click="open()">新建流程</button></div>
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="rows" :columns="columns">
    <template #actions="{ row }">
      <button @click="open(row)">编辑</button>
      <button @click="editDiagram(row)">流程图</button>
      <button @click="setStatus(row, row.status === 'active' ? 'disable' : 'enable')">{{ row.status === 'active' ? '停用' : '启用' }}</button>
    </template>
  </DataTable>
  <div v-if="form" class="dialog-mask" @click.self="form = null">
    <div class="card" style="width:min(640px,96vw)">
      <h3>{{ form.id ? '编辑流程' : '新建流程' }}</h3>
      <div class="field"><label>流程名称 *</label><input v-model="form.name" /></div>
      <div class="field"><label>适用范围</label>
        <select v-model="form.scope_type"><option value="all">全部</option><option value="department">部门</option><option value="project">项目</option></select>
      </div>
      <div class="field" v-if="form.scope_type !== 'all'"><label>范围 ID（逗号分隔）</label><input v-model="form.scope_ids_text" placeholder="例如 1,2" /></div>
      <div class="field"><label>优先级（数字越小越优先）</label><input type="number" v-model="form.priority" /></div>
      <div class="field" v-if="!form.id"><label>审批级数预设</label>
        <select v-model="form.preset">
          <option value="0">0 级（提交即通过）</option>
          <option value="1">1 级（项目负责人）</option>
          <option value="2">2 级（项目负责人 + 部门负责人）</option>
          <option value="4">4 级示例</option>
        </select>
      </div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="save">保存</button><button @click="form = null">取消</button></div>
    </div>
  </div>
  <div v-if="diagram" class="dialog-mask" @click.self="diagram = null">
    <div class="card" style="width:min(720px,96vw)">
      <h3>流程图：{{ diagram.name }}（版本 {{ diagram.version }}）</h3>
      <p class="muted">拖动审批节点可以调整顺序。点击节点可改名称、审批人和超时小时。</p>
      <div class="flow canvas">
        <div v-for="(n, i) in diagram.nodes" :key="n.id" class="flow-item"
          :draggable="!['start', 'end'].includes(n.type)"
          @dragstart="dragIndex = i" @dragover.prevent @drop="dropNode(i)"
          @click="selected = i">
          <div class="node" :class="[n.type, { on: selected === i }]">{{ n.name }}
            <div class="muted" v-if="n.approver_type">审批人：{{ APPROVER[n.approver_type] || n.approver_type }}</div>
          </div>
          <div v-if="i < diagram.nodes.length - 1" class="arrow">↓</div>
        </div>
      </div>
      <div class="row">
        <button @click="addNode('approval')">添加审批节点</button>
        <button @click="addNode('cc')">添加抄送节点</button>
        <button @click="addNode('condition')">添加条件分支</button>
        <button class="danger" @click="removeNode">删除选中节点</button>
      </div>
      <div v-if="current && !['start', 'end'].includes(current.type)" class="card">
        <div class="field"><label>节点名称</label><input v-model="current.name" @input="syncJson" /></div>
        <div class="field" v-if="current.type === 'approval'"><label>审批人</label>
          <select v-model="current.approver_type" @change="syncJson">
            <option v-for="(label, key) in APPROVER" :key="key" :value="key">{{ label }}</option>
          </select>
        </div>
        <div class="field" v-if="current.type === 'approval'"><label>超时小时</label><input type="number" v-model="current.timeout_hours" @input="syncJson" /></div>
        <div class="field" v-if="current.type !== 'condition'"><label>下一节点</label>
          <select :value="nextOf(current.id)" @change="setNext(current.id, $event.target.value)">
            <option v-for="n in diagram.nodes" :key="n.id" :value="n.id">{{ n.name }}</option>
          </select>
        </div>
        <div v-if="current.type === 'condition'">
          <div class="field" v-for="(branch, bi) in current.branches || []" :key="bi">
            <label>分支 {{ bi + 1 }}</label>
            <div class="row">
              <select v-model="branch.field" @change="syncJson"><option value="hours">工时</option><option value="project_id">项目</option></select>
              <select v-model="branch.op" @change="syncJson"><option value=">">大于</option><option value=">=">大于等于</option><option value="<">小于</option><option value="<=">小于等于</option><option value="=">等于</option></select>
              <input type="number" v-model="branch.value" @input="syncJson" />
              <select v-model="branch.to" @change="syncJson"><option v-for="n in diagram.nodes" :key="n.id" :value="n.id">{{ n.name }}</option></select>
            </div>
          </div>
          <button @click="addBranch">添加分支</button>
          <div class="field"><label>其他情况走向</label>
            <select v-model="current.default_to" @change="syncJson"><option v-for="n in diagram.nodes" :key="n.id" :value="n.id">{{ n.name }}</option></select>
          </div>
        </div>
      </div>
      <div class="field"><label>节点定义 JSON</label><textarea v-model="diagram.json" rows="10"></textarea></div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row">
        <button @click="validate">校验</button>
        <button class="primary" @click="saveDiagram">保存流程图</button>
        <button @click="diagram = null">关闭</button>
      </div>
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS } from '../components/table'
const APPROVER = { project_manager: '项目负责人', department_head: '部门负责人', role: '指定角色', user: '指定用户', self_select: '提交人自选' }
const SCOPE = { all: '全部', department: '部门', project: '项目' }
const rows = ref([]); const error = ref(''); const form = ref(null); const formError = ref(''); const diagram = ref(null)
const dragIndex = ref(null); const selected = ref(null)
const current = computed(() => diagram.value && selected.value != null ? diagram.value.nodes[selected.value] : null)
function syncJson() {
  const nodes = diagram.value.nodes
  let edges = diagram.value.edges || []
  const branched = nodes.some(n => n.type === 'condition')
  if (!branched) {
    edges = []
    for (let i = 0; i < nodes.length - 1; i++) edges.push({ from: nodes[i].id, to: nodes[i + 1].id })
  }
  diagram.value.edges = edges
  diagram.value.json = JSON.stringify({ nodes, edges }, null, 2)
}
function nextOf(id) {
  const edge = (diagram.value.edges || []).find(e => e.from === id)
  return edge ? edge.to : ''
}
function setNext(id, to) {
  const edges = diagram.value.edges || []
  const edge = edges.find(e => e.from === id)
  if (edge) edge.to = to
  else edges.push({ from: id, to })
  diagram.value.edges = edges
  const nodes = diagram.value.nodes
  diagram.value.json = JSON.stringify({ nodes, edges }, null, 2)
}
function addBranch() {
  if (!current.value || current.value.type !== 'condition') return
  if (!current.value.branches) current.value.branches = []
  const end = diagram.value.nodes.find(n => n.type === 'end')
  current.value.branches.push({ field: 'hours', op: '>', value: 8, to: end ? end.id : '' })
  syncJson()
}
function dropNode(i) {
  const from = dragIndex.value
  dragIndex.value = null
  if (from == null || from === i) return
  const nodes = diagram.value.nodes
  if (['start', 'end'].includes(nodes[from].type) || ['start', 'end'].includes(nodes[i].type)) return
  const [moved] = nodes.splice(from, 1)
  nodes.splice(i, 0, moved)
  selected.value = i
  syncJson()
}
function addNode(type) {
  const nodes = diagram.value.nodes
  const end = nodes.findIndex(n => n.type === 'end')
  const at = end < 0 ? nodes.length : end
  const id = type + Date.now()
  const node = { id, type, name: type === 'cc' ? '抄送' : type === 'condition' ? '条件分支' : '审批', approver_type: type === 'approval' ? 'project_manager' : undefined, timeout_hours: type === 'approval' ? 24 : undefined }
  if (type === 'condition') { node.branches = [{ field: 'hours', op: '>', value: 8, to: nodes[at] ? nodes[at].id : 'end' }]; node.default_to = nodes[at] ? nodes[at].id : 'end' }
  nodes.splice(at, 0, node)
  selected.value = at
  syncJson()
}
function removeNode() {
  if (!current.value || ['start', 'end'].includes(current.value.type)) { formError.value = '请选择要删除的审批、抄送或条件节点'; return }
  diagram.value.nodes.splice(selected.value, 1)
  selected.value = null
  syncJson()
}
const columns = [
  { key: 'name', label: '流程名称' }, { key: 'scope_type', label: '适用范围', get: r => SCOPE[r.scope_type] || r.scope_type },
  { key: 'priority', label: '优先级' }, { key: 'current_version', label: '版本' }, { key: 'status', label: '状态', status: true }, ...AUDIT_COLUMNS
]
function presetDef(n) {
  const nodes = [{ id: 'start', type: 'start', name: '提交' }]
  const edges = []
  if (n === 0) {
    edges.push({ from: 'start', to: 'end' })
  } else {
    const types = ['project_manager', 'department_head', 'role', 'user']
    let prev = 'start'
    for (let i = 1; i <= n; i++) {
      const id = 'a' + i
      nodes.push({ id, type: 'approval', name: '第' + i + '级审批', approver_type: types[(i - 1) % types.length], timeout_hours: 24 })
      edges.push({ from: prev, to: id }); prev = id
    }
    edges.push({ from: prev, to: 'end' })
  }
  nodes.push({ id: 'end', type: 'end', name: '结束' })
  return { nodes, edges }
}
async function load() { try { rows.value = (await api('/api/v1/approval-flows')).data } catch (e) { error.value = e.message } }
function open(row) {
  formError.value = ''
  form.value = row
    ? { id: row.id, name: row.name, scope_type: row.scope_type || 'all', scope_ids_text: Array.isArray(row.scope_ids) ? row.scope_ids.join(',') : '', priority: row.priority || 10 }
    : { id: null, name: '', scope_type: 'all', scope_ids_text: '', priority: 10, preset: '2' }
}
async function save() {
  formError.value = ''
  if (!form.value.name.trim()) { formError.value = '流程名称必填'; return }
  const body = {
    name: form.value.name,
    scope_type: form.value.scope_type,
    scope_ids: form.value.scope_ids_text ? form.value.scope_ids_text.split(',').map(s => Number(s.trim())).filter(Boolean) : [],
    priority: Number(form.value.priority)
  }
  if (!form.value.id) body.definition = presetDef(Number(form.value.preset))
  try {
    await api(form.value.id ? '/api/v1/approval-flows/' + form.value.id : '/api/v1/approval-flows', { method: form.value.id ? 'PUT' : 'POST', body: JSON.stringify(body) })
    form.value = null; await load()
  } catch (e) { formError.value = e.message }
}
async function editDiagram(row) {
  formError.value = ''
  try {
    const body = await api('/api/v1/approval-flows/' + row.id + '/diagram')
    const def = body.data.definition
    diagram.value = { id: row.id, name: row.name, version: body.data.version, nodes: def.nodes || [], edges: def.edges || [], json: JSON.stringify(def, null, 2) }
  } catch (e) { error.value = e.message }
}
async function validate() {
  formError.value = ''
  try {
    const def = JSON.parse(diagram.value.json)
    await api('/api/v1/approval-flows/' + diagram.value.id + '/diagram/validate', { method: 'POST', body: JSON.stringify({ definition: def }) })
    formError.value = '校验通过'
    diagram.value.nodes = def.nodes || []
  } catch (e) { formError.value = e.message }
}
async function saveDiagram() {
  formError.value = ''
  try {
    const def = JSON.parse(diagram.value.json)
    await api('/api/v1/approval-flows/' + diagram.value.id + '/diagram', { method: 'PUT', body: JSON.stringify({ definition: def }) })
    diagram.value = null; await load()
  } catch (e) { formError.value = e.message }
}
async function setStatus(row, action) {
  try { await api('/api/v1/approval-flows/' + row.id + '/' + action, { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
onMounted(load)
</script>

<style scoped>
.canvas { padding: 8px; border: 1px dashed #cbd5e1; border-radius: 8px; }
.node.on { outline: 2px solid #2563eb; }
.flow-item { cursor: grab; }
</style>
