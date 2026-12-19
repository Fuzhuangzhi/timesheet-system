<template>
  <view class="page" v-if="sheet">
    <text>{{ sheet.project_code }} {{ sheet.project_name }}</text>
    <text>{{ sheet.work_date }} {{ sheet.hours }} 小时</text>
    <text>{{ sheet.description }}</text>
    <text>状态 {{ sheet.status }}</text>
    <text class="muted">创建 {{ sheet.created_by_name }} {{ sheet.created_at }}</text>
    <text class="muted">更新 {{ sheet.updated_by_name }} {{ sheet.updated_at }}</text>
    <text v-for="file in sheet.attachments || []" :key="file.id">{{ file.file_name }}</text>
    <text v-for="(item, index) in sheet.records || []" :key="index">{{ item.action }} {{ item.comment }}</text>
    <button v-if="sheet.status === 'pending'" @click="withdraw">撤回</button>
    <button v-if="sheet.status === 'rejected' || sheet.status === 'draft'" @click="submit">提交审批</button>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
export default {
  data() { return { id: null, sheet: null, error: '' } },
  onLoad(query) { this.id = query.id },
  async onShow() {
    if (!this.id) return
    this.sheet = (await request('/api/v1/timesheets/' + this.id)).data
  },
  methods: {
    async withdraw() {
      try {
        await request('/api/v1/timesheets/' + this.id + '/withdraw', 'POST', {})
        this.onShow()
      } catch (e) { this.error = e.message }
    },
    async submit() {
      try {
        await request('/api/v1/timesheets/' + this.id + '/submit', 'POST', {})
        this.onShow()
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 16px; display: flex; flex-direction: column; gap: 8px; }
.muted { color: #667085; }
.error { color: #b42318; }
</style>
