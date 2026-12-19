<template>
  <section class="panel">
    <div class="filters">
      <input v-model="keyword" placeholder="项目" />
      <select v-model="status"><option value="">全部状态</option><option value="draft">草稿</option><option value="pending">审批中</option><option value="approved">已通过</option><option value="rejected">已驳回</option></select>
      <input v-model="start" type="date" />
      <input v-model="end" type="date" />
      <button class="ghost" @click="load">查询</button>
    </div>
    <p class="muted">创建人、创建时间、更新人、更新时间的查询为产品侧建议，George 未逐项确认。</p>
    <ListToolbar list="timesheets" :selected="selected" :rows="visible" label-key="work_date" :fields="['description']" @done="load" />
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th></th><th>日期</th><th>项目</th><th>工时</th><th>状态</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th><th></th></tr></thead>
      <tbody>
        <tr v-for="row in visible" :key="row.id">
          <td><input type="checkbox" :value="row.id" v-model="selected" /></td>
          <td>{{ row.work_date }}</td>
          <td>{{ row.project_code }} {{ row.project_name }}</td>
          <td>{{ row.hours }}</td>
          <td><span class="tag" :class="statusTag(row.status)">{{ statusText(row.status) }}</span></td>
          <td>{{ row.created_by_name }}</td>
          <td>{{ formatTime(row.created_at) }}</td>
          <td>{{ row.updated_by_name }}</td>
          <td>{{ formatTime(row.updated_at) }}</td>
          <td>
            <button v-if="row.status === 'draft' || row.status === 'rejected'" class="ghost" @click="submit(row.id)">提交</button>
            <button v-if="row.status === 'pending'" class="ghost" @click="withdraw(row.id)">撤回</button>
            <button v-if="row.status === 'approved'" class="ghost" @click="$router.push('/my-timesheets/' + row.id + '/change')">修改申请</button>
          </td>
        </tr>
      </tbody>
    </table>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'
import { includesText, inRange, rows } from '../list'
import { currentUser, formatTime, statusTag, statusText } from '../session'

const list = ref([])
const selected = ref([])
const keyword = ref('')
const status = ref('')
const start = ref('')
const end = ref('')
const error = ref('')
const visible = computed(() => list.value.filter(row => (!status.value || row.status === status.value) && includesText(row.project_name, keyword.value) && inRange(row.work_date, start.value, end.value)))

async function load() {
  error.value = ''
  try {
    const mine = currentUser().id
    list.value = (await rows('/api/v1/timesheets')).filter(row => row.user_id === mine)
  } catch (e) { error.value = e.message }
}
async function submit(id) {
  try { await api('/api/v1/timesheets/' + id + '/submit', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function withdraw(id) {
  if (!confirm('确认撤回这条审批中的工时？')) return
  try { await api('/api/v1/timesheets/' + id + '/withdraw', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
