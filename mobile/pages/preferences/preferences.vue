<template>
  <view class="page">
    <text class="muted">站内消息始终接收。管理员关闭的渠道不可选。</text>
    <view v-for="item in rows" :key="item.channel" class="card">
      <text>{{ item.channel }}</text>
      <switch :checked="item.enabled" :disabled="item.locked" @change="item.enabled = $event.detail.value" />
    </view>
    <button type="primary" @click="save">保存</button>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
export default {
  data() { return { rows: [], error: '' } },
  async onShow() {
    this.rows = (await request('/api/v1/me/notification-preferences')).data || []
  },
  methods: {
    async save() {
      this.error = ''
      try {
        this.rows = (await request('/api/v1/me/notification-preferences', 'PUT', this.rows)).data || []
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 16px; display: flex; flex-direction: column; gap: 10px; }
.card { background: #fff; padding: 12px; display: flex; justify-content: space-between; }
.muted { color: #667085; }
.error { color: #b42318; }
</style>
