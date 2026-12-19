<template>
  <section class="panel">
    <div class="tabs">
      <button :class="{ active: tab === 'pending' }" @click="tab = 'pending'">待我审批</button>
      <button :class="{ active: tab === 'history' }" @click="tab = 'history'">已审批</button>
    </div>
    <div class="filters">
      <input v-model="keyword" placeholder="项目或申报人" />
      <button class="ghost" @click="load">查询</button>
    </div>
    <ListToolbar list="approvals" :selected="selected" :rows="visible" label-key="user_name" :fields="['description']" @done="load" />
    <div class="row">
      <button class="primary" :disabled="!selected.length" @click="batchApprove">批量通过</button>
      <button class="danger" :disabled="!selected.length" @click="batchReject">批量驳回</button>
    </div>
    <p v-if="error" class="error">{{ error }}</p>
    <div class="approval-split">
      <div class="table-wrap">
      <table>
        <thead><tr><th></th><th>申报人</th><th>项目</th><th>日期</th><th>工时</th><th>等待</th><th>标记</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th></tr></thead>
        <tbody>
          <tr v-for="row in visible" :key="row.id" @click="open(row)">
            <td><input type="checkbox" :value="row.id" v-model="selected" @click.stop /></td>
            <td>{{ row.user_name }}</td>
            <td>{{ row.project_name }}</td>
            <td>{{ row.work_date }}</td>
            <td>{{ row.hours }}</td>
            <td>{{ row.wait_text || '' }}{{ row.is_overdue && row.overdue_text ? '，超时 ' + row.overdue_text : '' }}</td>
            <td>
              <span v-if="row.is_overdue" class="tag red">超时</span>
              <span v-if="row.transferred" class="tag yellow">转交</span>
              <span v-if="row.pending_assignee" class="tag red">待指定审批人</span>
            </td>
            <td>{{ row.created_by_name }}</td>
            <td>{{ formatTime(row.created_at) }}</td>
            <td>{{ row.updated_by_name }}</td>
            <td>{{ formatTime(row.updated_at) }}</td>
          </tr>
        </tbody>
      </table>
      </div>
      <aside v-if="detail" class="panel">
        <h3>申报详情</h3>
        <p>{{ detail.user_name }} {{ detail.work_date }} {{ detail.hours }} 小时</p>
        <p>{{ detail.description }}</p>
        <p v-for="file in detail.attachments || []" :key="file.id"><button class="ghost" @click="downloadFile(file)">{{ file.file_name }}</button></p>
        <ul><li v-for="(item, index) in detail.records || []" :key="index">{{ item.action }} {{ item.comment }}</li></ul>
        <label>审批意见</label>
        <textarea v-model="comment"></textarea>
        <div class="row" v-if="tab === 'pending'">
          <button class="primary" @click="approve(detail.id)">通过</button>
          <button class="danger" @click="reject(detail.id)">驳回</button>
        </div>
      </aside>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api, download } from '../api'
import ListToolbar from '../components/ListToolbar.vue'
import { includesText } from '../list'
import { formatTime } from '../session'

const tab = ref('pending')
const pending = ref([])
const history = ref([])
const selected = ref([])
const keyword = ref('')
const detail = ref(null)
const comment = ref('')
const error = ref('')
const visible = computed(() => (tab.value === 'pending' ? pending.value : history.value).filter(row => includesText((row.user_name || '') + (row.project_name || ''), keyword.value)))

async function load() {
  error.value = ''
  try {
    pending.value = (await api('/api/v1/approvals/pending')).data || []
    history.value = (await api('/api/v1/approvals/history')).data || []
  } catch (e) { error.value = e.message }
}
async function open(row) {
  detail.value = (await api('/api/v1/timesheets/' + row.id)).data
}
async function approve(id) {
  try {
    await api('/api/v1/approvals/' + id + '/approve', { method: 'POST', body: JSON.stringify({ comment: comment.value }) })
    detail.value = null
    await load()
  } catch (e) { error.value = e.message }
}
async function reject(id) {
  if (!comment.value.trim()) { error.value = '驳回必须填写原因'; return }
  try {
    await api('/api/v1/approvals/' + id + '/reject', { method: 'POST', body: JSON.stringify({ reason: comment.value }) })
    detail.value = null
    await load()
  } catch (e) { error.value = e.message }
}
async function batchApprove() {
  try {
    await api('/api/v1/approvals/batch-approve', { method: 'POST', body: JSON.stringify({ ids: selected.value, comment: comment.value }) })
    await load()
  } catch (e) { error.value = e.message }
}
async function batchReject() {
  const reason = comment.value || prompt('批量驳回必须填写原因')
  if (!reason) { error.value = '驳回必须填写原因'; return }
  try {
    await api('/api/v1/approvals/batch-reject', { method: 'POST', body: JSON.stringify({ ids: selected.value, reason }) })
    await load()
  } catch (e) { error.value = e.message }
}
async function downloadFile(file) {
  await download('/api/v1/attachments/' + file.id + '/download', file.file_name)
}
onMounted(load)
</script>
