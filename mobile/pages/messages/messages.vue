<template>
  <view class="page">
    <button @click="doExport">导出</button>
    <button @click="doImport">导入</button>
    <button @click="markSelected">批量标为已读</button>
    <button @click="deleteSelected">批量删除已选</button>
    <text class="muted">消息由系统产生，导入不会新增消息。错误详情只提供下载。</text>
    <text>{{ notice }}</text>
    <button v-if="errorJob" @click="downloadErrors">下载错误详情</button>
    <view v-for="item in rows" :key="item.id" class="card">
      <checkbox :checked="selected.includes(item.id)" @click="toggle(item.id)" />
      <text>{{ item.title }}</text>
      <text>{{ item.content }}</text>
      <text class="muted">{{ item.created_at }} {{ item.read_at ? '已读' : '未读' }}</text>
      <text class="muted">站内消息。外部渠道如已开启，当前仍为本地模拟发送。</text>
      <button v-if="!item.read_at" @click="read(item.id)">标为已读</button>
    </view>
  </view>
</template>

<script>
import { request, requireLogin } from '../../common/api.js'
import { batchDelete, batchUpdate, exportList, importList } from '../../common/list.js'
export default {
  data() { return { rows: [], selected: [], notice: '', errorJob: null } },
  async onShow() {
    requireLogin()
    this.rows = (await request('/api/v1/notifications')).data || []
  },
  methods: {
    toggle(id) {
      this.selected = this.selected.includes(id) ? this.selected.filter(item => item !== id) : this.selected.concat(id)
    },
    async read(id) {
      await request('/api/v1/notifications/' + id + '/read', 'POST', {})
      this.onShow()
    },
    async doExport() {
      try { await exportList('notifications') } catch (e) { this.notice = e.message }
    },
    async doImport() {
      try {
        const body = await importList('notifications')
        this.notice = body.data.message
        this.errorJob = body.data.has_errors ? body.data.job_id : null
      } catch (e) { this.notice = e.message }
    },
    async markSelected() {
      if (!this.selected.length) { this.notice = '请先勾选消息'; return }
      try {
        await batchUpdate('notifications', this.selected, { read: true })
        this.selected = []
        this.onShow()
      } catch (e) { this.notice = e.message }
    },
    async deleteSelected() {
      if (!this.selected.length) { this.notice = '请先勾选消息'; return }
      try {
        await batchDelete('notifications', this.selected)
        this.selected = []
        this.onShow()
      } catch (e) { this.notice = e.message }
    },
    downloadErrors() {
      uni.downloadFile({
        url: 'http://127.0.0.1:8080/api/v1/lists/notifications/import/' + this.errorJob + '/errors',
        header: { Authorization: 'Bearer ' + uni.getStorageSync('token') }
      })
    }
  }
}
</script>

<style>
.page { padding: 16px; }
.card { background: #fff; padding: 12px; margin-bottom: 12px; }
.muted { color: #667085; display: block; }
</style>
