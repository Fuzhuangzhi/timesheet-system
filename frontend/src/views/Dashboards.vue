<template>
  <section class="panel split">
    <div>
      <h3>组件库</h3>
      <button v-for="item in library" :key="item.type" class="ghost" @click="add(item)">{{ item.title }}</button>
      <button class="primary" @click="create">新建方案</button>
      <ListToolbar list="dashboards" :selected="selected" :rows="dashboards" label-key="name" :fields="['name']" @done="load" />
      <div class="side-list">
        <button v-for="item in dashboards" :key="item.id" :class="{ active: current?.id === item.id }" @click="open(item)">
          <input type="checkbox" :value="item.id" v-model="selected" @click.stop />
          {{ item.name }}
          <div class="muted">{{ item.created_by_name }} {{ item.created_at }}</div>
          <div class="muted">{{ item.updated_by_name }} {{ item.updated_at }}</div>
        </button>
      </div>
    </div>
    <div v-if="current">
      <label>方案名称</label><input v-model="current.name" />
      <label>刷新间隔（秒）</label><input v-model="current.refresh_seconds" />
      <div class="stats">
        <div v-for="(widget, index) in widgets" :key="index" class="stat" @click="active = widget">
          <div>{{ widget.title }}</div>
          <strong>{{ widget.type }}</strong>
          <button class="ghost" @click.stop="widgets.splice(index, 1)">移除</button>
        </div>
      </div>
      <div v-if="active">
        <label>组件标题</label><input v-model="active.title" />
        <label>数据来源</label>
        <select v-model="active.source">
          <option value="approved_hours">已通过工时</option>
          <option value="by_project">按项目分布</option>
          <option value="by_user">人员排行</option>
          <option value="by_department">按部门分布</option>
          <option value="by_date">按日期趋势</option>
          <option value="status_counts">审批状态分布</option>
          <option value="overdue">审批超时</option>
          <option value="unreported">未申报人员</option>
        </select>
      </div>
      <p v-if="error" class="error">{{ error }}</p>
      <div class="row">
        <button class="ghost" @click="preview">预览</button>
        <button class="primary" @click="save(true)">保存并发布</button>
      </div>
    </div>
  </section>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'

const router = useRouter()
const dashboards = ref([])
const current = ref(null)
const widgets = ref([])
const active = ref(null)
const selected = ref([])
const error = ref('')
const library = [
  { type: 'metric', title: '指标卡', source: 'approved_hours' },
  { type: 'bar', title: '柱状图', source: 'by_project' },
  { type: 'line', title: '折线图', source: 'by_project' },
  { type: 'pie', title: '饼图', source: 'by_project' },
  { type: 'rank', title: '排行榜', source: 'by_user' },
  { type: 'table', title: '明细列表', source: 'by_user' },
  { type: 'overdue', title: '审批超时列表', source: 'overdue' },
  { type: 'table', title: '未申报人员', source: 'unreported' }
]

async function load() { dashboards.value = (await api('/api/v1/dashboards')).data || [] }
function create() {
  current.value = { name: '新大屏', refresh_seconds: 10, published: false }
  widgets.value = []
}
function open(item) {
  current.value = { ...item }
  widgets.value = [...(item.widgets || [])]
}
function add(item) { widgets.value.push({ ...item }) }
async function save(publish) {
  error.value = ''
  try {
    const payload = { ...current.value, widgets: widgets.value, published: publish }
    if (current.value.id) await api('/api/v1/dashboards/' + current.value.id, { method: 'PUT', body: JSON.stringify(payload) })
    else {
      const body = await api('/api/v1/dashboards', { method: 'POST', body: JSON.stringify(payload) })
      current.value.id = body.data.id
    }
    await load()
  } catch (e) { error.value = e.message }
}
function preview() {
  if (current.value?.id) router.push('/dashboards/' + current.value.id + '/view')
}
onMounted(() => load().catch(e => { error.value = e.message }))
</script>
