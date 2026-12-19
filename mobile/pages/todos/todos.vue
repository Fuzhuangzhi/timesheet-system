<template>
  <view class="page">
    <button @click="doExport">导出</button>
    <button @click="doImport">导入</button>
    <text class="muted">待办由系统按职责生成，导入不会新增待办。错误详情只提供下载。</text>
    <text>{{ notice }}</text>
    <button v-if="errorJob" @click="downloadErrors">下载错误详情</button>
    <view v-for="item in rows" :key="item.id" class="card" @click="open(item)">
      <text>{{ typeText(item.type) }}</text>
      <text>{{ item.timesheet && item.timesheet.project_name }} {{ item.timesheet && item.timesheet.user_name }}</text>
      <text :class="{ overdue: item.is_overdue }">等待 {{ item.wait_text || '' }}{{ item.is_overdue && item.overdue_text ? '，超时 ' + item.overdue_text : '' }}</text>
      <text class="muted">{{ item.created_at }}</text>
    </view>
  </view>
</template>

<script>
import { request, requireLogin } from '../../common/api.js'
import { exportList, importList } from '../../common/list.js'
export default {
  data() { return { rows: [], notice: '', errorJob: null } },
  async onShow() {
    requireLogin()
    this.rows = (await request('/api/v1/todos')).data || []
  },
  methods: {
    typeText(type) {
      return ({ pending_approval: '待审批', rejected_to_revise: '被驳回待修改', approval_overdue: '审批超时', pending_assignee: '待指定审批人' })[type] || type
    },
    async doExport() {
      try { await exportList('todos') } catch (e) { this.notice = e.message }
    },
    async doImport() {
      try {
        const body = await importList('todos')
        this.notice = body.data.message
        this.errorJob = body.data.has_errors ? body.data.job_id : null
      } catch (e) { this.notice = e.message }
    },
    downloadErrors() {
      uni.downloadFile({
        url: 'http://127.0.0.1:8080/api/v1/lists/todos/import/' + this.errorJob + '/errors',
        header: { Authorization: 'Bearer ' + uni.getStorageSync('token') }
      })
    },
    open(item) {
      if (item.type === 'rejected_to_revise') uni.navigateTo({ url: '/pages/detail/detail?id=' + item.target_id })
      else uni.switchTab({ url: '/pages/approval/approval' })
    }
  }
}
</script>

<style>
.page { padding: 16px; }
.card { background: #fff; padding: 12px; margin-bottom: 12px; }
.muted { color: #667085; display: block; }
.overdue { color: #b42318; }
</style>
