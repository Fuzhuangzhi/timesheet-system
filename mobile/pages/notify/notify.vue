<template>
  <view class="page">
    <view class="card">
      <text class="strong">接收渠道</text>
      <text class="muted">站内消息始终接收。管理员关闭的渠道不可选。</text>
      <view v-for="item in channels" :key="item.channel" class="line">
        <view>
          <text>{{ item.label }}</text>
          <text class="muted">{{ item.locked ? '始终接收' : (item.available ? '' : '管理员已关闭') }}</text>
        </view>
        <switch :checked="item.enabled" :disabled="item.locked || !item.available" @change="toggleChannel(item, $event)" />
      </view>
    </view>
    <view class="card">
      <text class="strong">接收哪些通知</text>
      <view v-for="item in events" :key="item.event" class="line">
        <text>{{ item.label }}</text>
        <switch :checked="item.enabled" @change="toggleEvent(item, $event)" />
      </view>
    </view>
    <button type="primary" @click="save">保存通知设置</button>
    <text class="error">{{ error }}</text>
    <text class="muted">{{ notice }}</text>
  </view>
</template>
<script>
import { request } from '../../common/api.js'
export default {
  data() { return { channels: [], events: [], error: '', notice: '' } },
  async onShow() { await this.load() },
  methods: {
    async load() {
      this.error = ''
      try {
        const body = await request('/api/v1/me/notification-preferences')
        this.channels = body.data.channels || []
        this.events = body.data.events || []
      } catch (e) { this.error = e.message }
    },
    toggleChannel(item, e) { item.enabled = !!e.detail.value },
    toggleEvent(item, e) { item.enabled = !!e.detail.value },
    async save() {
      this.error = ''
      this.notice = ''
      const channels = {}
      this.channels.forEach(item => { if (!item.locked) channels[item.channel] = !!item.enabled })
      const events = this.events.filter(item => item.enabled).map(item => item.event)
      try {
        const body = await request('/api/v1/me/notification-preferences', 'PUT', { channels, events })
        this.channels = body.data.channels || []
        this.events = body.data.events || []
        this.notice = '通知设置已保存'
      } catch (e) { this.error = e.message }
    }
  }
}
</script>
<style>
.page { padding: 12px; }
.card { background: #fff; border-radius: 8px; padding: 12px; margin-bottom: 12px; display: flex; flex-direction: column; gap: 8px; }
.line { display: flex; justify-content: space-between; align-items: center; }
.strong { font-weight: 600; }
.muted { color: #64748b; font-size: 12px; }
.error { color: #dc2626; }
</style>
