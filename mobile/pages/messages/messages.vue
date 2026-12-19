<template>
  <view class="page">
    <view v-for="m in rows" :key="m.id" class="card" @click="read(m)">
      <text class="strong">{{ m.title }}</text>
      <text>{{ m.content }}</text>
      <text class="muted">{{ fmt(m.created_at) }} {{ m.read_at ? '已读' : '未读' }}</text>
    </view>
    <text v-if="!rows.length" class="muted">暂无消息</text>
    <text class="error">{{ error }}</text>
  </view>
</template>
<script>
import { request } from '../../common/api.js'
export default {
  data() { return { rows: [], error: '' } },
  onShow() { this.load() },
  methods: {
    fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 19) : '' },
    async load() { try { this.rows = (await request('/api/v1/notifications')).data || [] } catch (e) { this.error = e.message } },
    async read(m) {
      if (m.read_at) return
      try { await request('/api/v1/notifications/' + m.id + '/read', 'POST', {}); await this.load() } catch (e) { this.error = e.message }
    }
  }
}
</script>
<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.card { background: #fff; padding: 12px; border-radius: 8px; display: flex; flex-direction: column; gap: 4px; }
.strong { font-weight: bold; }
.muted { color: #64748b; }
.error { color: #b42318; }
</style>
