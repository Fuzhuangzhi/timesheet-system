<template>
  <h2>审批中心</h2>
  <div class="approval-layout">
    <div>
      <div class="tabs">
        <button :class="{ active: tab === 'pending' }" @click="switchTab('pending')">待我审批 {{ pendingCount }}</button>
        <button :class="{ active: tab === 'done' }" @click="switchTab('done')">已审批</button>
        <button :class="{ active: tab === 'cc' }" @click="switchTab('cc')">抄送我的</button>
      </div>
      <div class="row">
        <input v-model="f.project" placeholder="项目" />
        <input v-model="f.user" placeholder="申报人" />
        <select v-model="f.status"><option value="">全部状态</option><option value="pending">待审批</option><option value="approved">已通过</option><option value="rejected">已驳回</option></select>
      </div>
      <ListTools v-if="tab !== 'cc'" list-key="timesheets" :selected="selected" :batch-fields="batchFields" @changed="reload" />
      <div class="row" v-if="tab === 'pending'">
        <button class="primary" @click="batch('approve')">批量通过</button>
        <button @click="batch('reject')">批量驳回</button>
        <span class="muted">已选 {{ selected.length }} 条。超过 24 小时未处理记为审批超时。</span>
      </div>
      <p v-if="error" class="error">{{ error }}</p>
      <p v-if="notice" class="muted">{{ notice }}</p>
      <DataTable :rows="filtered" :columns="columns" selectable v-model="selected">
        <template #actions="{ row }"><button @click="open(row)">详情</button></template>
      </DataTable>
    </div>
    <aside class="card detail-panel">
      <h3>申报详情</h3>
      <p v-if="!detail" class="muted">选择一条记录查看详情。</p>
      <template v-else>
        <p class="muted">{{ sheetNo(detail) }}</p>
        <p>申报人：{{ detail.user_name }} · {{ detail.user_login }}</p>
        <p>项目：{{ detail.project_name }}</p>
        <p>工作日期：{{ detail.work_date }}</p>
        <p>工时：{{ detail.hours }} 小时</p>
        <p>工作内容：{{ detail.description }}</p>
        <div v-if="detail.pending_change" class="compare">
          <div>
            <h4>原内容</h4>
            <p>工时：{{ detail.hours }}</p>
            <p>工作内容：{{ detail.description }}</p>
          </div>
          <div>
            <h4>修改后内容</h4>
            <p :class="{ changed: detail.pending_change.hours != null && String(detail.pending_change.hours) !== String(detail.hours) }">工时：{{ detail.pending_change.hours ?? detail.hours }}</p>
            <p :class="{ changed: detail.pending_change.description != null && detail.pending_change.description !== detail.description }">工作内容：{{ detail.pending_change.description ?? detail.description }}</p>
            <p>修改原因：{{ detail.pending_change.reason }}</p>
          </div>
        </div>
        <h4>附件</h4>
        <div v-for="a in detail.attachments || []" :key="a.id" class="row">
          <span>{{ a.file_name || a.name }}</span>
          <button @click="download('/api/v1/attachments/' + a.id + '/download', a.file_name || a.name)">下载</button>
        </div>
        <p v-if="!(detail.attachments || []).length" class="muted">无附件</p>
        <h4>审批记录</h4>
        <div v-for="(r, i) in detail.records || []" :key="i">{{ fmt(r.created_at) }} {{ r.operator_name || '' }} {{ r.action }} {{ r.comment || '' }}</div>
        <template v-if="tab === 'pending' && current">
          <div class="field"><label>审批意见（驳回时必填）</label><textarea v-model="comment" rows="3"></textarea></div>
          <p v-if="actionError" class="error">{{ actionError }}</p>
          <div class="row">
            <button class="danger" @click="rejectCurrent">驳回</button>
            <button class="primary" @click="approveCurrent">通过</button>
          </div>
        </template>
      </template>
    </aside>
  </div>
  <div v-if="rejecting" class="dialog-mask" @click.self="rejecting = null">
    <div class="card">
      <h3>批量驳回</h3>
      <div class="field"><label>驳回原因 *</label><textarea v-model="rejecting.reason"></textarea></div>
      <p v-if="rejectError" class="error">{{ rejectError }}</p>
      <div class="row"><button class="danger" @click="confirmReject">确认驳回</button><button @click="rejecting = null">取消</button></div>
    </div>
  </div>
  <div v-if="batchApprove" class="dialog-mask" @click.self="batchApprove = false">
    <div class="card">
      <h3>批量通过</h3>
      <p>确认通过选中的 {{ selected.length }} 条？</p>
      <div class="row"><button class="primary" @click="confirmBatchApprove">确认通过</button><button @click="batchApprove = false">取消</button></div>
    </div>
  </div>
</template>
<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api, download } from '../api'
import DataTable from '../components/DataTable.vue'
import ListTools from '../components/ListTools.vue'
import { AUDIT_COLUMNS, fmt, matchText } from '../components/table'
const tab = ref('pending'); const rows = ref([]); const selected = ref([]); const error = ref(''); const notice = ref('')
const detail = ref(null); const current = ref(null); const comment = ref(''); const actionError = ref('')
const rejecting = ref(null); const rejectError = ref(''); const batchApprove = ref(false); const pendingCount = ref(0)
const f = reactive({ user: '', project: '', status: '' })
const batchFields = [{ key: 'description', label: '工作内容' }]
const columns = [
  { key: 'user_name', label: '申报人' },
  { key: 'project_name', label: '项目' },
  { key: 'work_date', label: '日期' },
  { key: 'hours', label: '工时' },
  { key: 'submitted_at', label: '提交时间', time: true },
  { key: 'status', label: '状态', status: true },
  ...AUDIT_COLUMNS
]
function sheetNo(r) { return 'TS-' + String(r.work_date || '').replaceAll('-', '') + '-' + String(r.id).padStart(4, '0') }
const filtered = computed(() => rows.value.filter(r =>
  (matchText(r.user_name, f.user) || matchText(r.user_login, f.user)) &&
  matchText(r.project_name, f.project) &&
  (!f.status || r.status === f.status)))
async function reload() {
  error.value = ''; selected.value = []; detail.value = null; current.value = null
  try {
    if (tab.value === 'pending') {
      rows.value = (await api('/api/v1/approvals/pending')).data || []
      pendingCount.value = rows.value.length
    } else if (tab.value === 'done') {
      rows.value = (await api('/api/v1/approvals/handled')).data || []
    } else {
      const msgs = (await api('/api/v1/notifications')).data || []
      const ids = [...new Set(msgs.filter(m => m.event === 'cc' && m.timesheet_id).map(m => m.timesheet_id))]
      const list = []
      for (const id of ids) {
        try { list.push((await api('/api/v1/timesheets/' + id)).data) } catch {}
      }
      rows.value = list
    }
  } catch (e) { error.value = e.message }
}
function switchTab(next) { tab.value = next; reload() }
async function open(row) {
  current.value = row; comment.value = ''; actionError.value = ''
  try { detail.value = (await api('/api/v1/timesheets/' + row.id)).data } catch (e) { detail.value = row; error.value = e.message }
}
async function approveCurrent() {
  actionError.value = ''
  try {
    await api('/api/v1/approvals/' + current.value.id + '/approve', { method: 'POST', body: JSON.stringify({ comment: comment.value, version: current.value.version }) })
    await reload()
  } catch (e) { actionError.value = e.message }
}
async function rejectCurrent() {
  actionError.value = ''
  if (!comment.value.trim()) { actionError.value = '驳回原因必填'; return }
  try {
    await api('/api/v1/approvals/' + current.value.id + '/reject', { method: 'POST', body: JSON.stringify({ reason: comment.value, version: current.value.version }) })
    await reload()
  } catch (e) { actionError.value = e.message }
}
function batch(kind) {
  if (!selected.value.length) { error.value = '请先勾选要处理的记录'; return }
  if (kind === 'reject') { rejecting.value = { reason: '' }; return }
  batchApprove.value = true
}
async function confirmBatchApprove() {
  try {
    const body = await api('/api/v1/approvals/batch-approve', { method: 'POST', body: JSON.stringify({ ids: selected.value }) })
    notice.value = '已通过 ' + body.data.processed + ' 条'
    batchApprove.value = false
    await reload()
  } catch (e) { error.value = e.message; batchApprove.value = false }
}
async function confirmReject() {
  rejectError.value = ''
  if (!rejecting.value.reason.trim()) { rejectError.value = '驳回原因必填'; return }
  try {
    const body = await api('/api/v1/approvals/batch-reject', { method: 'POST', body: JSON.stringify({ ids: selected.value, reason: rejecting.value.reason }) })
    notice.value = '已驳回 ' + body.data.processed + ' 条'
    rejecting.value = null
    await reload()
  } catch (e) { rejectError.value = e.message }
}
onMounted(reload)
</script>
<style scoped>
.approval-layout { display: grid; grid-template-columns: minmax(0, 1fr) 320px; gap: 16px; align-items: start; }
.detail-panel { position: sticky; top: 12px; }
.compare { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.changed { color: #d97706; }
</style>
