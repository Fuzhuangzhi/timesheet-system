<template>
  <div class="row tools">
    <button v-if="listKey" @click="exportList">导出</button>
    <template v-if="listKey && importable">
      <button @click="download('/api/v1/lists/' + listKey + '/import-template', listKey + '-模板.xlsx')">下载导入模板</button>
      <label class="filebtn">导入<input type="file" accept=".xlsx,.csv" hidden @change="importFile" /></label>
      <button v-if="errorJob" @click="download('/api/v1/lists/' + listKey + '/import/' + errorJob + '/errors', '错误详情.xlsx')">下载错误详情</button>
    </template>
    <template v-if="listKey && batchable && selected.length">
      <button v-if="batchFields.length" @click="batchOpen = true">批量修改（{{ selected.length }}）</button>
      <button class="danger" @click="batchDelete">批量删除（{{ selected.length }}）</button>
    </template>
    <span v-if="notice" class="muted">{{ notice }}</span>
    <span v-if="error" class="error">{{ error }}</span>
  </div>
  <div v-if="batchOpen" class="dialog-mask" @click.self="batchOpen = false">
    <div class="card">
      <h3>批量修改</h3>
      <div v-for="f in batchFields" :key="f.key" class="row">
        <label>{{ f.label }}</label>
        <select v-if="f.options" v-model="changes[f.key]">
          <option value="">不修改</option>
          <option v-for="o in f.options" :key="o.value" :value="o.value">{{ o.label }}</option>
        </select>
        <input v-else v-model="changes[f.key]" :placeholder="f.label" />
      </div>
      <div class="row">
        <button class="primary" @click="batchUpdate">保存</button>
        <button @click="batchOpen = false">取消</button>
      </div>
    </div>
  </div>
  <div v-if="deleteItems" class="dialog-mask" @click.self="deleteItems = null">
    <div class="card">
      <h3>确认批量删除</h3>
      <p v-if="deleteItems.length">将删除以下 {{ deleteItems.length }} 条数据：</p>
      <ul><li v-for="it in deleteItems" :key="it.id">{{ it.label }}</li></ul>
      <p v-if="!deleteItems.length" class="muted">没有可删除的数据。</p>
      <div class="row">
        <button v-if="deleteItems.length" class="danger" @click="confirmDelete">确认删除</button>
        <button @click="deleteItems = null">取消</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { api, download } from '../api'

const props = defineProps({
  listKey: String,
  selected: { type: Array, default: () => [] },
  importable: { type: Boolean, default: true },
  batchable: { type: Boolean, default: true },
  batchFields: { type: Array, default: () => [] }
})
const emit = defineEmits(['changed'])
const notice = ref('')
const error = ref('')
const errorJob = ref(null)
const batchOpen = ref(false)
const changes = reactive({})

async function exportList() {
  error.value = ''
  try {
    const path = props.listKey === 'audit-logs' ? '/api/v1/audit-logs/export' : '/api/v1/lists/' + props.listKey + '/export'
    await download(path, props.listKey + (props.listKey === 'audit-logs' ? '.csv' : '.xlsx'))
  } catch (e) { error.value = e.message }
}

async function importFile(event) {
  const file = event.target.files[0]
  event.target.value = ''
  if (!file) return
  notice.value = ''
  error.value = ''
  errorJob.value = null
  const data = new FormData()
  data.append('file', file)
  try {
    const body = await api('/api/v1/lists/' + props.listKey + '/import', { method: 'POST', body: data })
    const d = body.data || {}
    if (d.has_errors) {
      errorJob.value = d.job_id
      notice.value = '导入存在错误，请下载错误详情查看'
    } else {
      notice.value = '导入完成，成功 ' + (d.success_rows ?? d.success ?? '') + ' 行'
    }
    emit('changed')
  } catch (e) {
    error.value = e.message
  }
}

async function batchUpdate() {
  error.value = ''
  const payload = {}
  for (const [k, v] of Object.entries(changes)) if (v !== '' && v != null) payload[k] = v
  try {
    const body = await api('/api/v1/lists/' + props.listKey + '/batch-update', { method: 'POST', body: JSON.stringify({ ids: props.selected, changes: payload }) })
    notice.value = '批量修改完成，已处理 ' + (body.data.processed ?? 0) + ' 条'
    batchOpen.value = false
    emit('changed')
  } catch (e) { error.value = e.message }
}

const deleteItems = ref(null)
async function batchDelete() {
  error.value = ''
  try {
    const body = await api('/api/v1/lists/' + props.listKey + '/batch-delete/preview', { method: 'POST', body: JSON.stringify({ ids: props.selected }) })
    deleteItems.value = body.data.items || []
  } catch (e) { error.value = e.message }
}
async function confirmDelete() {
  error.value = ''
  deleteItems.value = null
  try {
    const body = await api('/api/v1/lists/' + props.listKey + '/batch-delete', { method: 'POST', body: JSON.stringify({ ids: props.selected, confirmed: true }) })
    notice.value = '批量删除完成，已处理 ' + (body.data.processed ?? 0) + ' 条'
    emit('changed')
  } catch (e) { error.value = e.message }
}
</script>
