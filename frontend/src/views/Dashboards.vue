<template>
  <h2>大屏配置</h2>
  <div class="row"><button class="primary" @click="open()">新建大屏</button></div>
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="rows" :columns="columns">
    <template #actions="{ row }">
      <button @click="show(row)">展示</button>
      <button @click="open(row)">编辑</button>
      <button class="danger" @click="remove(row)">删除</button>
    </template>
  </DataTable>
  <div v-if="form" class="dialog-mask" @click.self="form = null">
    <div class="card">
      <h3>{{ form.id ? '编辑大屏' : '新建大屏' }}</h3>
      <div class="field"><label>名称 *</label><input v-model="form.name" /></div>
      <div class="field"><label>刷新间隔（秒）</label><input type="number" v-model="form.refresh_seconds" /></div>
      <div class="field"><label>展示组件</label>
        <label><input type="checkbox" v-model="form.widgets" value="by_project" /> 按项目工时</label>
        <label><input type="checkbox" v-model="form.widgets" value="by_user" /> 按人员工时</label>
      </div>
      <label><input type="checkbox" v-model="form.published" /> 发布</label>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="save">保存</button><button @click="form = null">取消</button></div>
    </div>
  </div>
  <div v-if="screen" class="dialog-mask" @click.self="screen = null">
    <div class="card" style="width:min(1100px,96vw);background:#0b1f33;color:#e2e8f0">
      <h3>{{ screen.dashboard?.name || screen.name || '可视化大屏' }}</h3>
      <div class="widgets">
        <section v-if="showWidget('by_project')">
          <h4>按项目工时</h4>
          <div v-for="row in screen.by_project || []" :key="row.name" class="bar-row"><span>{{ row.name }}</span><i :style="{ width: widthOf(screen.by_project, row) }"></i><b>{{ row.hours ?? 0 }}</b></div>
        </section>
        <section v-if="showWidget('by_user')">
          <h4>按人员工时</h4>
          <div v-for="row in screen.by_user || []" :key="row.name" class="bar-row"><span>{{ row.name }}</span><i :style="{ width: widthOf(screen.by_user, row) }"></i><b>{{ row.hours ?? 0 }}</b></div>
        </section>
      </div>
      <button @click="screen = null">关闭</button>
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS } from '../components/table'
const rows = ref([]); const error = ref(''); const form = ref(null); const formError = ref(''); const screen = ref(null)
const columns = [{ key: 'name', label: '名称' }, { key: 'refresh_seconds', label: '刷新间隔' }, { key: 'published', label: '发布', get: r => r.published ? '已发布' : '未发布' }, ...AUDIT_COLUMNS]
const summary = computed(() => {
  const s = screen.value || {}
  const out = {}
  for (const [k, v] of Object.entries(s)) if (typeof v === 'number' || typeof v === 'string') out[k] = v
  return out
})
async function load() { try { rows.value = (await api('/api/v1/dashboards')).data } catch (e) { error.value = e.message } }
function open(row) {
  formError.value = ''
  const widgets = row && Array.isArray(row.widgets) && row.widgets.length ? row.widgets : ['by_project', 'by_user']
  form.value = row ? { id: row.id, name: row.name, refresh_seconds: row.refresh_seconds || 60, published: !!row.published, widgets } : { id: null, name: '', refresh_seconds: 60, published: false, widgets: ['by_project', 'by_user'] }
}
function showWidget(key) {
  const widgets = screen.value?.widgets || screen.value?.dashboard?.widgets || []
  return !widgets.length || widgets.includes(key)
}
function widthOf(list, row) {
  const values = (list || []).map(r => Number(r.hours || 0))
  return Math.round(Number(row.hours || 0) / Math.max(1, ...values) * 100) + '%'
}
async function save() {
  formError.value = ''
  if (!form.value.name.trim()) { formError.value = '名称必填'; return }
  try { await api(form.value.id ? '/api/v1/dashboards/' + form.value.id : '/api/v1/dashboards', { method: form.value.id ? 'PUT' : 'POST', body: JSON.stringify(form.value) }); form.value = null; await load() } catch (e) { formError.value = e.message }
}
async function show(row) { try { screen.value = (await api('/api/v1/dashboards/' + row.id + '/data')).data } catch (e) { error.value = e.message } }
async function remove(row) {
  if (!confirm('确认删除大屏 ' + row.name + '？')) return
  try { await api('/api/v1/dashboards/' + row.id, { method: 'DELETE' }); await load() } catch (e) { error.value = e.message }
}
onMounted(load)
</script>

<style scoped>
.widgets { display: grid; grid-template-columns: 1fr 1fr; gap: 16px; }
.bar-row { display: grid; grid-template-columns: 120px 1fr 48px; gap: 8px; align-items: center; margin: 6px 0; }
.bar-row i { display: block; height: 12px; background: #38bdf8; border-radius: 4px; }
</style>
