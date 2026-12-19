<template>
  <div>
    <div class="toolbar">
      <button v-if="!auditOnly" class="ghost" @click="pick">导入</button>
      <button v-if="!auditOnly" class="ghost" @click="template">下载模板</button>
      <button class="ghost" @click="exportList">导出</button>
      <button v-if="!auditOnly" class="ghost" :disabled="!selected.length" @click="batchOpen = true">批量修改</button>
      <button v-if="!auditOnly" class="danger" :disabled="!selected.length" @click="prepareDelete">批量删除</button>
      <input v-if="!auditOnly" ref="file" type="file" hidden @change="importFile" />
      <span v-if="auditOnly" class="muted">操作记录只可查询和导出，不能导入、修改或删除。</span>
    </div>
    <p v-if="notice" class="muted">{{ notice }}</p>
    <button v-if="errorJob" class="ghost" @click="downloadErrors">下载错误详情</button>
    <p v-if="error" class="error">{{ error }}</p>

    <div v-if="batchOpen" class="mask" @click="batchOpen = false"></div>
    <div v-if="batchOpen" class="modal">
      <h3>批量修改</h3>
      <p class="muted">只处理当前列表中已勾选且有权限的数据。没有权限的数据不会显示，也不会被修改。</p>
      <label>字段</label>
      <select v-model="field"><option v-for="item in fields" :key="item" :value="item">{{ item }}</option></select>
      <label>新值</label>
      <input v-model="value" />
      <div class="row">
        <button class="primary" @click="batchUpdate">保存</button>
        <button class="ghost" @click="batchOpen = false">取消</button>
      </div>
    </div>

    <div v-if="deleteOpen" class="mask" @click="deleteOpen = false"></div>
    <div v-if="deleteOpen" class="modal">
      <h3>确认批量删除</h3>
      <p>将删除以下有权限的数据。没有权限的数据不会出现在这里，也不会被删除。</p>
      <ul><li v-for="row in deleteRows" :key="row.id">{{ row.label }}</li></ul>
      <div class="row">
        <button class="danger" @click="batchDelete">确认删除</button>
        <button class="ghost" @click="deleteOpen = false">取消</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { api, download } from '../api'

const props = defineProps({
  list: { type: String, required: true },
  selected: { type: Array, default: () => [] },
  rows: { type: Array, default: () => [] },
  labelKey: { type: String, default: 'name' },
  fields: { type: Array, default: () => ['name'] },
  auditOnly: { type: Boolean, default: false }
})
const emit = defineEmits(['done'])
const file = ref(null)
const notice = ref('')
const error = ref('')
const errorJob = ref(null)
const batchOpen = ref(false)
const deleteOpen = ref(false)
const deleteRows = ref([])
const field = ref(props.fields[0])
const value = ref('')

function pick() { file.value?.click() }

async function template() {
  error.value = ''
  try { await download('/api/v1/lists/' + props.list + '/import-template', props.list + '-template.xlsx') }
  catch (e) { error.value = e.message }
}

async function exportList() {
  error.value = ''
  try {
    if (props.list === 'audit-logs') await download('/api/v1/audit-logs/export', 'audit-logs.csv')
    else await download('/api/v1/lists/' + props.list + '/export', props.list + '.xlsx')
  } catch (e) { error.value = e.message }
}

async function importFile(event) {
  const chosen = event.target.files[0]
  if (!chosen) return
  const data = new FormData()
  data.append('file', chosen)
  try {
    const body = await api('/api/v1/lists/' + props.list + '/import', { method: 'POST', body: data })
    notice.value = body.data.message
    errorJob.value = body.data.has_errors ? body.data.job_id : null
    emit('done')
  } catch (e) { error.value = e.message }
  event.target.value = ''
}

async function downloadErrors() {
  await download('/api/v1/lists/' + props.list + '/import/' + errorJob.value + '/errors', 'import-errors.xlsx')
}

function prepareDelete() {
  const visible = new Map(props.rows.map(row => [row.id, row]))
  deleteRows.value = props.selected.filter(id => visible.has(id)).map(id => {
    const row = visible.get(id)
    return { id, label: row[props.labelKey] || row.code || row.login_name || row.name || String(id) }
  })
  deleteOpen.value = true
}

async function batchUpdate() {
  const body = await api('/api/v1/lists/' + props.list + '/batch-update', {
    method: 'POST',
    body: JSON.stringify({ ids: props.selected, changes: { [field.value]: value.value } })
  })
  notice.value = '已处理 ' + body.data.processed + ' 条，未处理 ' + body.data.unprocessed + ' 条'
  batchOpen.value = false
  emit('done')
}

async function batchDelete() {
  const body = await api('/api/v1/lists/' + props.list + '/batch-delete', {
    method: 'POST',
    body: JSON.stringify({ ids: deleteRows.value.map(row => row.id), confirmed: true })
  })
  notice.value = '已处理 ' + body.data.processed + ' 条，未处理 ' + body.data.unprocessed + ' 条'
  deleteOpen.value = false
  emit('done')
}
</script>
