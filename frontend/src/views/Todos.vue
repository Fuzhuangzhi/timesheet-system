<template>
  <h2>我的待办</h2>
  <div class="tabs">
    <button :class="{ active: type === '' }" @click="type = ''; load()">全部</button>
    <button :class="{ active: type === 'approval' }" @click="type = 'approval'; load()">待审批</button>
    <button :class="{ active: type === 'rejected' }" @click="type = 'rejected'; load()">被驳回</button>
    <button :class="{ active: type === 'assignee' }" @click="type = 'assignee'; load()">待指定审批人</button>
  </div>
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="rows" :columns="columns">
    <template #cell-overdue="{ row }">{{ row.is_overdue ? '已超时' : '' }}</template>
  </DataTable>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS, statusText } from '../components/table'
const TYPE = { approval: '待审批', rejected: '被驳回', assignee: '待指定审批人', change: '修改申请' }
const columns = [
  { key: 'type', label: '待办类型', get: r => TYPE[r.type] || r.type },
  { key: 'user', label: '申报人', get: r => r.timesheet?.user_name },
  { key: 'project', label: '项目', get: r => r.timesheet?.project_name },
  { key: 'date', label: '工作日期', get: r => r.timesheet?.work_date },
  { key: 'hours', label: '工时', get: r => r.timesheet?.hours },
  { key: 'status', label: '状态', get: r => statusText(r.timesheet?.status) },
  { key: 'overdue', label: '超时' },
  { key: 'created_at', label: '待办生成时间', time: true },
  ...AUDIT_COLUMNS
]
const rows = ref([]); const type = ref(''); const error = ref('')
async function load() {
  error.value = ''
  try { rows.value = (await api('/api/v1/todos' + (type.value ? '?type=' + type.value : ''))).data } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
