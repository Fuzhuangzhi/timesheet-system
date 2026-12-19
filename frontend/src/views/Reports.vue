<template>
  <h2>报表中心</h2>
  <div class="row"><button class="primary" @click="open()">新建报表</button></div>
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="rows" :columns="columns">
    <template #actions="{ row }">
      <button @click="view(row)">查看</button>
      <button @click="open(row)">配置</button>
    </template>
  </DataTable>
  <div v-if="data" class="card">
    <h3>{{ data.report?.name }}</h3>
    <div v-if="data.report?.display_type === 'bar' || data.report?.display_type === 'line'" class="chart">
      <div v-for="row in data.rows || []" :key="row.name" class="bar-row">
        <span>{{ row.name }}</span>
        <i :style="{ width: barWidth(row) }"></i>
        <b>{{ row.hours ?? row.total_hours ?? 0 }}</b>
      </div>
    </div>
    <DataTable v-else :rows="data.rows || []" :columns="dataColumns" />
  </div>
  <div v-if="form" class="dialog-mask" @click.self="form = null">
    <div class="card">
      <h3>{{ form.id ? '配置报表' : '新建报表' }}</h3>
      <div class="field"><label>报表名称 *</label><input v-model="form.name" /></div>
      <div class="field"><label>统计维度</label>
        <select v-model="form.dimension"><option value="user">按人员</option><option value="project">按项目</option></select>
      </div>
      <div class="field"><label>展示方式</label>
        <select v-model="form.display_type"><option value="table">表格</option><option value="bar">柱状图</option><option value="line">折线图</option></select>
      </div>
      <div class="field"><label>共享范围</label>
        <select v-model="form.share_scope"><option value="private">仅本人</option><option value="tenant">本租户</option></select>
      </div>
      <p v-if="formError" class="error">{{ formError }}</p>
      <div class="row"><button class="primary" @click="save">保存</button><button @click="form = null">取消</button></div>
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS } from '../components/table'
const rows = ref([]); const error = ref(''); const form = ref(null); const formError = ref(''); const data = ref(null)
const columns = [
  { key: 'name', label: '报表名称' }, { key: 'metric_scope', label: '统计口径' },
  { key: 'display_type', label: '展示方式' }, { key: 'share_scope', label: '共享范围' }, ...AUDIT_COLUMNS
]
const dataColumns = computed(() => Object.keys((data.value?.rows || [])[0] || { name: '', hours: '' }).map(k => ({ key: k, label: k })))
async function load() { try { rows.value = (await api('/api/v1/reports')).data } catch (e) { error.value = e.message } }
function open(row) {
  formError.value = ''
  form.value = row ? { id: row.id, name: row.name, dimension: 'user', display_type: row.display_type || 'table', share_scope: row.share_scope || 'private' } : { id: null, name: '', dimension: 'user', display_type: 'table', share_scope: 'private' }
}
async function save() {
  formError.value = ''
  if (!form.value.name.trim()) { formError.value = '报表名称必填'; return }
  const body = { name: form.value.name, dimensions: [form.value.dimension], display_type: form.value.display_type, share_scope: form.value.share_scope, metric_scope: 'approved' }
  try { await api(form.value.id ? '/api/v1/reports/' + form.value.id : '/api/v1/reports', { method: form.value.id ? 'PUT' : 'POST', body: JSON.stringify(body) }); form.value = null; await load() } catch (e) { formError.value = e.message }
}
function barWidth(row) {
  const values = (data.value?.rows || []).map(r => Number(r.hours ?? r.total_hours ?? 0))
  const max = Math.max(1, ...values)
  return Math.round(Number(row.hours ?? row.total_hours ?? 0) / max * 100) + '%'
}
async function view(row) {
  try { data.value = (await api('/api/v1/reports/' + row.id + '/data')).data } catch (e) { error.value = e.message }
}
onMounted(load)
</script>

<style scoped>
.chart { display: grid; gap: 8px; }
.bar-row { display: grid; grid-template-columns: 140px 1fr 60px; gap: 8px; align-items: center; }
.bar-row i { display: block; height: 14px; background: #2563eb; border-radius: 4px; }
</style>
