<template>
  <view class="page">
    <view v-for="item in rows" :key="item.id" class="card" @click="open(item.id)">
      <text>{{ item.name }}</text>
      <text class="muted">每 {{ item.refresh_seconds }} 秒刷新</text>
    </view>
    <view v-if="detail">
      <text>{{ detail.name }}</text>
      <text>已通过工时 {{ approved }}</text>
      <view v-for="row in detail.by_project || []" :key="row.key" class="card">{{ row.label }} {{ row.hours }}</view>
      <text>审批超时 {{ (detail.overdue || []).length }}</text>
      <text>今日未申报 {{ (detail.unreported || []).length }}</text>
      <view v-for="row in detail.unreported || []" :key="row.id" class="card">{{ row.label }}</view>
    </view>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request, requireLogin } from '../../common/api.js'
export default {
  data() { return { rows: [], detail: null, error: '' } },
  computed: {
    approved() { return (this.detail?.by_project || []).reduce((sum, row) => sum + Number(row.hours || 0), 0) }
  },
  async onShow() {
    requireLogin()
    try { this.rows = (await request('/api/v1/dashboards')).data || [] } catch (e) { this.error = e.message }
  },
  methods: {
    async open(id) {
      this.error = ''
      try { this.detail = (await request('/api/v1/dashboards/' + id + '/data')).data } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 16px; }
.card { background: #fff; padding: 12px; margin-bottom: 12px; }
.muted { color: #667085; display: block; }
.error { color: #b42318; }
</style>
