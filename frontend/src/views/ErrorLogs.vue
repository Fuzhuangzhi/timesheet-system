<template>
  <h2>接口错误日志</h2>
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="rows" :columns="columns">
    <template #actions="{ row }"><button @click="show(row)">详情</button></template>
  </DataTable>
  <div v-if="detail" class="drawer">
    <button @click="detail = null">关闭</button>
    <h3>错误详情</h3>
    <p>{{ detail.method }} {{ detail.path }} {{ detail.status_code }}</p>
    <p>{{ detail.message }}</p>
    <pre style="white-space:pre-wrap">{{ detail.stack }}</pre>
  </div>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS } from '../components/table'
const rows = ref([]); const error = ref(''); const detail = ref(null)
const columns = [
  { key: 'created_at', label: '时间', time: true }, { key: 'method', label: '方法' }, { key: 'path', label: '接口' },
  { key: 'status_code', label: '状态码' }, { key: 'message', label: '错误信息' }, { key: 'request_id', label: '请求编号' },
  ...AUDIT_COLUMNS
]
async function show(row) { try { detail.value = (await api('/api/v1/error-logs/' + row.id)).data } catch (e) { error.value = e.message } }
onMounted(async () => { try { rows.value = (await api('/api/v1/error-logs')).data } catch (e) { error.value = e.message } })
</script>
