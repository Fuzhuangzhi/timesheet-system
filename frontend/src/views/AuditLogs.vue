<template>
  <h2>操作记录</h2>
  <div class="row">
    <input v-model="f.operator" placeholder="操作人" />
    <input v-model="f.module" placeholder="模块" />
    <input v-model="f.action" placeholder="操作" />
    <input type="date" v-model="f.from" /><span>至</span><input type="date" v-model="f.to" />
  </div>
  <p class="muted">操作记录只支持导出，不支持导入、批量修改和批量删除。</p>
  <ListTools list-key="audit-logs" :importable="false" :batchable="false" />
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable :rows="filtered" :columns="columns" />
</template>
<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import ListTools from '../components/ListTools.vue'
import { AUDIT_COLUMNS, inRange, loadAll, matchText } from '../components/table'
const rows = ref([]); const error = ref('')
const f = reactive({ operator: '', module: '', action: '', from: '', to: '' })
const columns = [
  { key: 'created_at', label: '操作时间', time: true }, { key: 'operator_name', label: '操作人' },
  { key: 'module', label: '模块' }, { key: 'action', label: '操作' }, { key: 'result', label: '结果' },
  { key: 'client', label: '客户端' }, { key: 'path', label: '接口' },
  ...AUDIT_COLUMNS
]
const filtered = computed(() => rows.value.filter(r => matchText(r.operator_name, f.operator) && matchText(r.module, f.module) && matchText(r.action, f.action) && inRange(r.created_at, f.from, f.to)))
onMounted(async () => { try { rows.value = await loadAll(api, '/api/v1/audit-logs') } catch (e) { error.value = e.message } })
</script>
