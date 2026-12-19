<template>
  <view class="page">
    <view v-for="item in rows" :key="item.id" class="card">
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
export default {
  data() { return { rows: [] } },
  async onShow() {
    requireLogin()
    this.rows = (await request('/api/v1/notifications')).data || []
  },
  methods: {
    async read(id) {
      await request('/api/v1/notifications/' + id + '/read', 'POST', {})
      this.onShow()
    }
  }
}
</script>

<style>
.page { padding: 16px; }
.card { background: #fff; padding: 12px; margin-bottom: 12px; }
.muted { color: #667085; display: block; }
</style>
