<template>
  <view class="page">
    <button @click="doExport">导出</button>
    <button @click="doImport">导入</button>
    <text>{{ notice }}</text>
    <button v-if="errorJob" @click="downloadErrors">下载错误详情</button>
    <view class="tabs">
      <text :class="{ active: tab === 'pending' }" @click="tab = 'pending'">待我审批</text>
      <text :class="{ active: tab === 'history' }" @click="tab = 'history'">已审批</text>
    </view>
    <view v-for="item in rows" :key="item.id + '-' + (item.acted_at || '')" class="card">
      <text>{{ item.user_name }} {{ item.project_name }} {{ item.hours }} 小时</text>
      <text :class="{ overdue: item.is_overdue }">{{ item.wait_text || item.status }}{{ item.is_overdue ? ' 超时' : '' }}{{ item.transferred ? ' 转交' : '' }}</text>
      <text class="muted">创建 {{ item.created_by_name }} {{ item.created_at }}</text>
      <view v-if="tab === 'pending'">
        <button @click="approve(item.id)">通过</button>
        <button @click="reject(item.id)">驳回</button>
      </view>
    </view>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request, requireLogin } from '../../common/api.js'
import { exportList, importList } from '../../common/list.js'
export default {
  data() { return { tab: 'pending', pending: [], history: [], error: '', notice: '', errorJob: null } },
  computed: {
    rows() { return this.tab === 'pending' ? this.pending : this.history }
  },
  async onShow() {
    requireLogin()
    this.pending = (await request('/api/v1/approvals/pending')).data || []
    this.history = (await request('/api/v1/approvals/history')).data || []
  },
  methods: {
    async doExport() {
      try { await exportList('approvals') } catch (e) { this.notice = e.message }
    },
    async doImport() {
      this.notice = ''
      this.errorJob = null
      try {
        const body = await importList('approvals')
        this.notice = body.data.message
        this.errorJob = body.data.has_errors ? body.data.job_id : null
        this.onShow()
      } catch (e) { this.notice = e.message }
    },
    downloadErrors() {
      uni.downloadFile({
        url: 'http://127.0.0.1:8080/api/v1/lists/approvals/import/' + this.errorJob + '/errors',
        header: { Authorization: 'Bearer ' + uni.getStorageSync('token') }
      })
    },
    async approve(id) {
      this.error = ''
      try {
        await request('/api/v1/approvals/' + id + '/approve', 'POST', { comment: '同意' })
        this.onShow()
      } catch (e) { this.error = e.message }
    },
    reject(id) {
      uni.showModal({
        title: '驳回原因',
        editable: true,
        success: async (res) => {
          if (!res.confirm) return
          if (!res.content) { this.error = '驳回必须填写原因'; return }
          try {
            await request('/api/v1/approvals/' + id + '/reject', 'POST', { reason: res.content })
            this.onShow()
          } catch (e) { this.error = e.message }
        }
      })
    }
  }
}
</script>

<style>
.page { padding: 16px; }
.tabs { display: flex; gap: 16px; margin-bottom: 12px; }
.active { color: #2f80ed; }
.card { background: #fff; padding: 12px; margin-bottom: 12px; }
.muted { color: #667085; display: block; }
.overdue, .error { color: #b42318; }
</style>
