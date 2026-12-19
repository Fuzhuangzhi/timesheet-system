<template>
  <section class="panel">
    <div class="filters">
      <input v-model="keyword" placeholder="操作人" />
      <input v-model="action" placeholder="操作类型" />
      <input v-model="moduleName" placeholder="模块" />
      <input v-model="start" type="date" />
      <input v-model="end" type="date" />
      <button class="ghost" @click="load">查询</button>
    </div>
    <ListToolbar list="audit-logs" audit-only @done="load" />
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th>时间</th><th>操作人</th><th>端</th><th>模块</th><th>操作</th><th>结果</th><th>说明</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th></tr></thead>
      <tbody>
        <tr v-for="row in visible" :key="row.id">
          <td>{{ formatTime(row.created_at) }}</td>
          <td>{{ row.operator_name }}</td>
          <td>{{ row.client }}</td>
          <td>{{ row.module }}</td>
          <td>{{ row.action }}</td>
          <td>{{ row.result }}</td>
          <td>{{ row.message }}</td>
          <td>{{ row.created_by_name }}</td>
          <td>{{ formatTime(row.created_at) }}</td>
          <td>{{ row.updated_by_name }}</td>
          <td>{{ formatTime(row.updated_at) }}</td>
        </tr>
      </tbody>
    </table>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import ListToolbar from '../components/ListToolbar.vue'
import { includesText, inRange, rows } from '../list'
import { formatTime } from '../session'

const list = ref([])
const keyword = ref('')
const action = ref('')
const moduleName = ref('')
const start = ref('')
const end = ref('')
const error = ref('')
const visible = computed(() => list.value.filter(row => includesText(row.operator_name, keyword.value) && includesText(row.action, action.value) && includesText(row.module, moduleName.value) && inRange(row.created_at, start.value, end.value)))
async function load() {
  try { list.value = await rows('/api/v1/audit-logs') } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
