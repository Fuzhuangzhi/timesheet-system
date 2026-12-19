<template>
  <view class="page">
    <text>{{ user.name }} / {{ user.login_name }}</text>
    <text class="muted">{{ roleText }}</text>
    <button @click="go('/pages/password/password')">修改密码</button>
    <button @click="go('/pages/bindings/bindings')">账号绑定</button>
    <button @click="go('/pages/preferences/preferences')">通知偏好</button>
    <button @click="go('/pages/todos/todos')">我的待办</button>
    <button @click="go('/pages/statistics/statistics')">工时统计</button>
    <button @click="go('/pages/dashboard/dashboard')">可视化大屏</button>
    <button @click="logout">退出登录</button>
  </view>
</template>

<script>
import { request, requireLogin } from '../../common/api.js'
export default {
  data() { return { user: {} } },
  computed: {
    roleText() { return (this.user.roles || []).map(item => item.name).join('、') }
  },
  async onShow() {
    requireLogin()
    this.user = (await request('/api/v1/auth/me')).data || {}
  },
  methods: {
    go(url) { uni.navigateTo({ url }) },
    async logout() {
      try { await request('/api/v1/auth/logout', 'POST', {}) } catch (e) {}
      uni.removeStorageSync('token')
      uni.reLaunch({ url: '/pages/login/login' })
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.muted { color: #667085; }
</style>
