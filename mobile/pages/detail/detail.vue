<template>
  <view class="page">
    <view class="card" v-if="sheet">
      <text class="strong">{{ sheet.user_name }} · {{ sheet.project_name }}</text>
      <text>工作日期：{{ sheet.work_date }}</text>
      <text>工时：{{ sheet.hours }} 小时</text>
      <text>状态：{{ statusText(sheet.status) }}</text>
      <text>工作内容：{{ sheet.description }}</text>
      <text v-if="sheet.pending_change">待审批的修改：{{ sheet.pending_change.hours }} 小时</text>
      <text>创建人：{{ sheet.created_by_name }} {{ fmt(sheet.created_at) }}</text>
      <text>更新人：{{ sheet.updated_by_name }} {{ fmt(sheet.updated_at) }}</text>
    </view>
    <view class="card">
      <text class="strong">附件（单个不超过 {{ limits.max_size_mb }}MB，最多 {{ limits.max_count }} 个）</text>
      <view v-for="a in attachments" :key="a.id" class="row">
        <text>{{ a.file_name || a.name }}</text>
        <button size="mini" v-if="canEdit" @click="removeFile(a)">删除</button>
      </view>
      <button size="mini" v-if="canEdit" @click="choose">上传附件</button>
    </view>
    <view class="card">
      <text class="strong">审批记录</text>
      <text v-for="(r, i) in records" :key="i">{{ fmt(r.created_at) }} {{ r.action }} {{ r.comment }}</text>
    </view>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request, upload } from '../../common/api.js'
const STATUS = { draft: '草稿', pending: '审批中', approved: '已通过', rejected: '已驳回' }
export default {
  data() { return { id: null, sheet: null, attachments: [], records: [], limits: { max_size_mb: 20, max_count: 5 }, error: '' } },
  computed: {
    canEdit() { return this.sheet && ['draft', 'rejected'].includes(this.sheet.status) }
  },
  onLoad(query) { this.id = query.id },
  onShow() { this.load() },
  methods: {
    statusText(s) { return STATUS[s] || s },
    fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '' },
    async load() {
      if (!this.id) return
      try {
        const data = (await request('/api/v1/timesheets/' + this.id)).data || {}
        this.sheet = data
        this.attachments = data.attachments || []
        this.records = data.records || []
      } catch (e) { this.error = e.message }
      try { this.limits = (await request('/api/v1/attachments/limits')).data } catch (e) {}
    },
    choose() {
      uni.chooseMessageFile ? uni.chooseMessageFile({ count: 1, success: res => this.send(res.tempFiles[0].path) })
        : uni.chooseImage({ count: 1, success: res => this.send(res.tempFilePaths[0]) })
    },
    async send(path) {
      this.error = ''
      try { await upload('/api/v1/timesheets/' + this.id + '/attachments', path); await this.load() } catch (e) { this.error = e.message }
    },
    async removeFile(a) {
      try { await request('/api/v1/attachments/' + a.id, 'DELETE'); await this.load() } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.card { background: #fff; padding: 12px; border-radius: 8px; display: flex; flex-direction: column; gap: 6px; }
.row { display: flex; gap: 8px; align-items: center; }
.strong { font-weight: bold; }
.error { color: #b42318; }
</style>
