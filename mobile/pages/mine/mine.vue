<template>
  <view class="page">
    <view class="card">
      <text class="strong">{{ user.nickname || user.name }}</text>
      <text>登录账号：{{ user.login_name }}</text>
      <text v-if="user.department_name">部门：{{ user.department_name }}</text>
      <text>手机号：{{ bindings.phone || user.phone || '未绑定' }}</text>
    </view>
    <button @click="go('/pages/messages/messages')">我的消息</button>
    <button @click="go('/pages/notify/notify')">通知设置</button>
    <view class="card">
      <text class="strong">修改密码</text>
      <input v-model="oldPassword" password placeholder="原密码" />
      <input v-model="newPassword" password placeholder="新密码" />
      <input v-model="confirm" password placeholder="确认新密码" />
      <button type="primary" @click="change">保存新密码</button>
    </view>
    <button @click="logout">退出登录</button>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request, clearToken } from '../../common/api.js'
export default {
  data() { return { user: {}, bindings: {}, oldPassword: '', newPassword: '', confirm: '', error: '' } },
  async onShow() {
    try {
      this.user = (await request('/api/v1/auth/me')).data || {}
      this.bindings = (await request('/api/v1/me/bindings')).data || {}
    } catch (e) { this.error = e.message }
  },
  methods: {
    go(url) { uni.navigateTo({ url }) },
    async change() {
      this.error = ''
      if (!this.oldPassword || !this.newPassword) { this.error = '请填写原密码和新密码'; return }
      if (this.newPassword !== this.confirm) { this.error = '两次输入的新密码不一致'; return }
      try {
        await request('/api/v1/me/password', 'POST', { old_password: this.oldPassword, new_password: this.newPassword, confirm_password: this.confirm })
        this.logout()
      } catch (e) { this.error = e.message }
    },
    async logout() {
      try { await request('/api/v1/auth/logout', 'POST', {}) } catch (e) {}
      clearToken()
      uni.reLaunch({ url: '/pages/login/login' })
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.card { background: #fff; padding: 12px; border-radius: 8px; display: flex; flex-direction: column; gap: 8px; }
.strong { font-weight: bold; }
.error { color: #b42318; }
</style>
