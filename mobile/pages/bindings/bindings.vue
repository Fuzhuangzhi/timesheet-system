<template>
  <view class="page">
    <text>手机号 {{ bindings.phone || '未绑定' }}</text>
    <text>微信 {{ bindings.wechat_bound ? '已绑定' : '未绑定' }}</text>
    <text>企业微信 {{ bindings.wecom_bound ? '已绑定' : '未绑定' }}</text>
    <input v-model="phone" placeholder="绑定手机号" />
    <input v-model="openid" placeholder="绑定微信 OpenID" />
    <button @click="save">保存绑定</button>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
export default {
  data() { return { bindings: {}, phone: '', openid: '', error: '' } },
  async onShow() {
    this.bindings = (await request('/api/v1/me/bindings')).data || {}
    this.phone = this.bindings.phone || ''
  },
  methods: {
    async save() {
      this.error = ''
      try {
        this.bindings = (await request('/api/v1/me/bindings', 'PUT', { phone: this.phone, wechat_openid: this.openid })).data
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.error { color: #b42318; }
</style>
