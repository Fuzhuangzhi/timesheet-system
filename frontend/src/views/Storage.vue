<template>
  <h2>文件存储配置</h2>
  <p v-if="error" class="error">{{ error }}</p>
  <h3>存储类型</h3>
  <div class="row"><input v-model="typeName" placeholder="存储类型名称" /><input v-model="typeAdapter" placeholder="适配标识，如 local / s3 / ftp" /><button @click="addType">新增类型</button></div>
  <DataTable :rows="types" :columns="typeColumns">
  <template #actions="{ row }">
    <button @click="editingType = { id: row.id, name: row.name, adapter: row.adapter }">编辑</button>
    <button @click="setTypeStatus(row, row.status === 'disabled' ? 'active' : 'disabled')">{{ row.status === 'disabled' ? '启用' : '停用' }}</button>
  </template>
</DataTable>
<div v-if="editingType" class="dialog-mask" @click.self="editingType = null">
  <div class="card">
    <h3>编辑存储类型</h3>
    <div class="field"><label>类型名称</label><input v-model="editingType.name" /></div>
    <div class="field"><label>适配标识</label><input v-model="editingType.adapter" /></div>
    <div class="row"><button class="primary" @click="saveType">保存</button><button @click="editingType = null">取消</button></div>
  </div>
</div>
  <h3>存储位置</h3>
  <div class="row">
    <select v-model="config.storage_type_id"><option value="">选择类型</option><option v-for="t in types" :key="t.id" :value="t.id">{{ t.name }}</option></select>
    <input v-model="config.name" placeholder="配置名称" />
    <input v-model="config.base_path" placeholder="路径或地址" />
    <button @click="saveConfig">保存配置</button>
    <button @click="testConfig">测试连接</button>
  </div>
  <p v-if="testMsg" class="muted">{{ testMsg }}</p>
  <DataTable :rows="configs" :columns="configColumns">
    <template #actions="{ row }"><button v-if="!row.is_active" @click="activate(row)">设为当前写入位置</button><span v-else class="tag">当前</span></template>
  </DataTable>
  <h3>附件限制</h3>
  <div class="row">
    <label>单个文件上限（MB）<input type="number" v-model="limits.max_size_mb" /></label>
    <label>每条最多附件数<input type="number" v-model="limits.max_count" /></label>
    <label>允许格式<input v-model="extText" /></label>
    <button class="primary" @click="saveLimits">保存限制</button>
  </div>
  <p class="muted">修改只影响之后的上传。</p>
</template>
<script setup>
import { onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS } from '../components/table'
const types = ref([]); const configs = ref([]); const error = ref(''); const testMsg = ref('')
const typeName = ref(''); const typeAdapter = ref('')
const config = reactive({ storage_type_id: '', name: '', base_path: '' })
const limits = reactive({ max_size_mb: 20, max_count: 5, allowed_extensions: [] })
const extText = ref('')
const typeColumns = [{ key: 'name', label: '类型名称' }, { key: 'adapter', label: '适配标识' }, { key: 'status', label: '状态', status: true }, ...AUDIT_COLUMNS]
const editingType = ref(null)
const configColumns = [
  { key: 'name', label: '配置名称' }, { key: 'storage_type_id', label: '类型', get: r => types.value.find(t => t.id === r.storage_type_id)?.name },
  { key: 'base_path', label: '路径' }, { key: 'is_active', label: '当前写入', get: r => r.is_active ? '是' : '' },
  ...AUDIT_COLUMNS
]
async function load() {
  error.value = ''
  try { types.value = (await api('/api/v1/storage-types')).data } catch (e) { error.value = e.message }
  try { configs.value = (await api('/api/v1/storage-configs')).data } catch (e) { error.value = e.message }
  try {
    const data = (await api('/api/v1/settings/attachment-limits')).data
    Object.assign(limits, data)
    extText.value = (data.allowed_extensions || []).join(',')
  } catch {}
}
async function addType() {
  if (!typeName.value.trim()) { error.value = '存储类型名称必填'; return }
  try { await api('/api/v1/storage-types', { method: 'POST', body: JSON.stringify({ name: typeName.value, adapter: typeAdapter.value }) }); typeName.value = ''; await load() } catch (e) { error.value = e.message }
}
async function saveType() {
  if (!editingType.value.name.trim()) { error.value = '存储类型名称必填'; return }
  try { await api('/api/v1/storage-types/' + editingType.value.id, { method: 'PUT', body: JSON.stringify({ name: editingType.value.name, adapter: editingType.value.adapter }) }); editingType.value = null; await load() } catch (e) { error.value = e.message }
}
async function setTypeStatus(row, status) {
  try { await api('/api/v1/storage-types/' + row.id, { method: 'PUT', body: JSON.stringify({ status }) }); await load() } catch (e) { error.value = e.message }
}
async function saveConfig() {
  try { await api('/api/v1/storage-configs', { method: 'POST', body: JSON.stringify({ ...config, storage_type_id: Number(config.storage_type_id) }) }); await load() } catch (e) { error.value = e.message }
}
async function testConfig() {
  try { const body = await api('/api/v1/storage-configs/test', { method: 'POST', body: JSON.stringify(config) }); testMsg.value = body.data.message || JSON.stringify(body.data) } catch (e) { testMsg.value = e.message }
}
async function activate(row) {
  try { await api('/api/v1/storage-configs/' + row.id + '/activate', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function saveLimits() {
  try {
    await api('/api/v1/settings/attachment-limits', { method: 'PUT', body: JSON.stringify({ max_size_mb: Number(limits.max_size_mb), max_count: Number(limits.max_count), allowed_extensions: extText.value.split(',').map(s => s.trim()).filter(Boolean) }) })
    await load()
  } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
