<template>
  <section class="panel split">
    <div>
      <button class="primary" @click="create">新建流程</button>
      <ListToolbar list="flows" :selected="selected" :rows="flows" label-key="name" :fields="['name']" @done="load" />
      <div class="side-list">
        <button v-for="flow in flows" :key="flow.id" :class="{ active: current?.id === flow.id }" @click="open(flow)">
          <input type="checkbox" :value="flow.id" v-model="selected" @click.stop />
          {{ flow.name }} <span class="tag" :class="statusTag(flow.status)">{{ statusText(flow.status) }}</span>
          <div class="muted">{{ flow.scope_type }} · 版本 {{ flow.current_version }}</div>
          <div class="muted">{{ flow.created_by_name }} {{ formatTime(flow.created_at) }}</div>
          <div class="muted">{{ flow.updated_by_name }} {{ formatTime(flow.updated_at) }}</div>
        </button>
      </div>
    </div>
    <div v-if="current">
      <div class="tabs">
        <button :class="{ active: tab === 'diagram' }" @click="tab = 'diagram'">流程图</button>
        <button :class="{ active: tab === 'avoid' }" @click="tab = 'avoid'">审批人回避</button>
        <button :class="{ active: tab === 'versions' }" @click="tab = 'versions'">版本记录</button>
      </div>
      <div v-if="tab === 'diagram'">
        <label>流程名称</label><input v-model="current.name" />
        <label>适用范围</label>
        <select v-model="current.scope_type"><option value="all">全部</option><option value="department">指定部门</option><option value="project">指定项目</option></select>
        <select v-if="current.scope_type === 'department'" multiple v-model="current.scope_ids"><option v-for="item in departments" :key="item.id" :value="item.id">{{ item.name }}</option></select>
        <select v-if="current.scope_type === 'project'" multiple v-model="current.scope_ids"><option v-for="item in projects" :key="item.id" :value="item.id">{{ item.code }} {{ item.name }}</option></select>
        <label>优先级</label><input v-model="current.priority" />
        <div class="row">
          <button class="ghost" @click="addNode('approval')">添加审批节点</button>
          <button class="ghost" @click="addNode('condition')">添加条件分支</button>
          <button class="ghost" @click="addNode('cc')">添加抄送节点</button>
        </div>
        <p class="muted">在画布上拖动节点调整位置，点击节点后可在下方修改审批人、时限和驳回去向。</p>
        <div class="flow-board" @mousemove="dragMove" @mouseup="drag = null" @mouseleave="drag = null">
          <svg class="flow-edges">
            <line v-for="(edge, index) in canvasEdges" :key="index" :x1="edge.x1" :y1="edge.y1" :x2="edge.x2" :y2="edge.y2" stroke="#64748b" stroke-width="2" />
          </svg>
          <button v-for="(node, index) in nodes" :key="'canvas-' + node.id" type="button" class="flow-canvas-node" :class="[node.type, { active: selectedNode?.id === node.id }]"
            :style="{ left: (node.x ?? 40) + 'px', top: (node.y ?? (24 + index * 78)) + 'px' }"
            @mousedown="startDrag(index, $event)" @click="selectedNode = node">
            {{ node.name || node.type }}
          </button>
        </div>
        <div v-for="(node, index) in nodes" :key="node.id" class="flow-node" @click="selectedNode = node">
          <strong>{{ node.name || node.type }}</strong>
          <span class="muted"> {{ node.type }}</span>
          <button v-if="node.type !== 'start' && node.type !== 'end'" class="ghost" @click.stop="removeNode(index)">删除</button>
          <button v-if="index > 1" class="ghost" @click.stop="move(index, -1)">上移</button>
          <button v-if="node.type !== 'start' && node.type !== 'end'" class="ghost" @click.stop="move(index, 1)">下移</button>
        </div>
        <div v-if="selectedNode && selectedNode.type === 'approval'">
          <label>节点名称</label><input v-model="selectedNode.name" />
          <label>审批人</label>
          <select v-model="selectedNode.approver_type">
            <option value="project_manager">项目负责人</option>
            <option value="department_head">部门负责人</option>
            <option value="specified_user">指定用户</option>
            <option value="specified_role">指定角色</option>
          </select>
          <select v-if="selectedNode.approver_type === 'specified_user'" v-model="selectedNode.approver_id"><option v-for="item in users" :key="item.id" :value="item.id">{{ item.display }}</option></select>
          <select v-if="selectedNode.approver_type === 'specified_role'" v-model="selectedNode.approver_id"><option v-for="item in roles" :key="item.id" :value="item.id">{{ item.name }}</option></select>
          <label>审批时限（小时）</label><input v-model="selectedNode.timeout_hours" />
          <label>驳回去向</label>
          <select v-model="selectedNode.reject_to">
            <option value="submitter">退回提交人</option>
            <option value="previous">退回上一级</option>
          </select>
        </div>
        <div v-if="selectedNode && selectedNode.type === 'condition'">
          <label>条件字段</label>
          <select v-model="selectedNode.field"><option value="hours">工时</option><option value="project_id">项目</option><option value="department_id">部门</option></select>
          <label>比较</label>
          <select v-model="selectedNode.op"><option>></option><option>>=</option><option>&lt;</option><option>=</option></select>
          <label>比较值</label><input v-model="selectedNode.value" />
        </div>
        <p class="muted">0 级流程只保留开始和结束。保存后只影响之后新提交的工时。</p>
        <p v-if="errors.length" class="error">{{ errors.join('；') }}</p>
        <p v-if="notice" class="ok">{{ notice }}</p>
        <div class="row">
          <button class="ghost" @click="validate">流程校验</button>
          <button class="primary" @click="save">保存并发布版本</button>
          <button class="ghost" @click="toggle">{{ current.status === 'active' ? '停用' : '启用' }}</button>
        </div>
      </div>
      <div v-else-if="tab === 'avoid'">
        <p>审批人不能审批自己提交的工时。审批人是提交人本人时，转给上一级审批人；上一级也是本人或不存在时，转给系统管理员。</p>
        <p>如果提交人本身就是唯一的系统管理员，由另一位管理员处理；没有其他管理员时，记录保持审批中，并标记为待指定审批人。</p>
      </div>
      <div v-else>
        <div v-for="item in versions" :key="item.version" class="flow-node">版本 {{ item.version }} · {{ item.created_at }}</div>
      </div>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'
import { formatTime, statusTag, statusText } from '../session'

const flows = ref([])
const departments = ref([])
const projects = ref([])
const users = ref([])
const roles = ref([])
const current = ref(null)
const nodes = ref([])
const selectedNode = ref(null)
const selected = ref([])
const versions = ref([])
const tab = ref('diagram')
const errors = ref([])
const notice = ref('')
const drag = ref(null)
const canvasEdges = computed(() => {
  const edges = []
  for (let i = 0; i < nodes.value.length - 1; i++) {
    const from = nodes.value[i]
    const to = nodes.value[i + 1]
    edges.push({
      x1: (from.x ?? 40) + 70,
      y1: (from.y ?? (24 + i * 78)) + 18,
      x2: (to.x ?? 40) + 70,
      y2: (to.y ?? (24 + (i + 1) * 78)) + 18
    })
  }
  return edges
})
function startDrag(index, event) {
  const node = nodes.value[index]
  drag.value = { index, dx: event.offsetX, dy: event.offsetY }
  selectedNode.value = node
}
function dragMove(event) {
  if (!drag.value) return
  const box = event.currentTarget.getBoundingClientRect()
  const node = nodes.value[drag.value.index]
  node.x = Math.max(0, event.clientX - box.left - drag.value.dx)
  node.y = Math.max(0, event.clientY - box.top - drag.value.dy)
}

async function load() {
  flows.value = (await api('/api/v1/approval-flows')).data || []
  departments.value = (await api('/api/v1/departments')).data || []
  projects.value = (await api('/api/v1/projects?page_size=100')).data || []
  users.value = (await api('/api/v1/directory/users')).data || []
  roles.value = (await api('/api/v1/roles')).data || []
}
async function open(flow) {
  current.value = { ...flow, scope_ids: [...(flow.scope_ids || [])] }
  const diagram = (await api('/api/v1/approval-flows/' + flow.id + '/diagram')).data
  nodes.value = (diagram.definition?.nodes || []).map((node, index) => ({ reject_to: 'submitter', x: 40, y: 24 + index * 78, ...node }))
  versions.value = (await api('/api/v1/approval-flows/' + flow.id + '/versions')).data || []
  selectedNode.value = null
  tab.value = 'diagram'
}
function create() {
  current.value = { name: '新审批流程', scope_type: 'all', scope_ids: [], priority: 30, status: 'disabled' }
  nodes.value = [
    { id: 'start', type: 'start', name: '提交' },
    { id: 'end', type: 'end', name: '结束' }
  ]
}
function addNode(type) {
  const id = type + Date.now()
  const node = type === 'approval'
    ? { id, type, name: '审批节点', approver_type: 'project_manager', timeout_hours: 24 }
    : type === 'condition'
      ? { id, type, name: '条件分支', field: 'hours', op: '>', value: 8 }
      : { id, type, name: '抄送' }
  nodes.value.splice(nodes.value.length - 1, 0, node)
}
function removeNode(index) { nodes.value.splice(index, 1) }
function move(index, delta) {
  const target = index + delta
  if (target < 1 || target >= nodes.value.length - 1) return
  const [node] = nodes.value.splice(index, 1)
  nodes.value.splice(target, 0, node)
}
function definition() {
  const edges = []
  for (let i = 0; i < nodes.value.length - 1; i++) edges.push({ from: nodes.value[i].id, to: nodes.value[i + 1].id })
  const packed = nodes.value.map(node => {
    if (node.type !== 'condition') return node
    return { ...node, branches: [{ field: node.field, op: node.op, value: Number(node.value), to: nodes.value[nodes.value.length - 1].id }], default_to: nodes.value[nodes.value.indexOf(node) + 1]?.id }
  })
  return { nodes: packed, edges }
}
async function validate() {
  errors.value = []
  if (!current.value.id) {
    errors.value = nodes.value.some(node => node.type === 'approval' && !node.approver_type) ? ['审批节点未设置审批人'] : []
    return
  }
  const body = await api('/api/v1/approval-flows/' + current.value.id + '/diagram/validate', { method: 'POST', body: JSON.stringify({ definition: definition() }) })
  errors.value = body.data.errors || []
}
async function save() {
  errors.value = []
  notice.value = ''
  try {
    const payload = { ...current.value, scope_ids: (current.value.scope_ids || []).map(Number), definition: definition() }
    if (current.value.id) await api('/api/v1/approval-flows/' + current.value.id, { method: 'PUT', body: JSON.stringify(payload) })
    else {
      const body = await api('/api/v1/approval-flows', { method: 'POST', body: JSON.stringify(payload) })
      current.value.id = body.data.id
    }
    notice.value = '已保存。新版本只影响之后提交的工时。'
    await load()
  } catch (e) { errors.value = [e.message] }
}
async function toggle() {
  const action = current.value.status === 'active' ? 'disable' : 'enable'
  await api('/api/v1/approval-flows/' + current.value.id + '/' + action, { method: 'POST' })
  await load()
  current.value.status = action === 'enable' ? 'active' : 'disabled'
}
onMounted(() => load().catch(e => { errors.value = [e.message] }))
</script>
