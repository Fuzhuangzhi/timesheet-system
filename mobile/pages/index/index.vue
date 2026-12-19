<template>
  <view class="page">
    <text>{{ user.nickname || user.name }} / {{ roleText }}</text>
    <text class="muted">可见范围按当前角色合并计算</text>
    <view class="card">本月已通过 {{ approved }} 小时 · 审批中 {{ pending }} · 已驳回 {{ rejected }}</view>
    <view class="card" @click="go('/pages/todos/todos')">我的待办 {{ todos.length }}</view>
    <button type="primary" @click="go('/pages/timesheet/timesheet')">申报工时</button>
    <text>今日申报</text>
    <view v-for="item in today" :key="item.id" class="card" @click="detail(item.id)">
      {{ item.project_name }} {{ item.hours }} 小时 · {{ item.status }}
      <text class="muted">创建 {{ item.created_by_name }} {{ item.created_at }}</text>
    </view>
    <text>最近消息</text>
    <view v-for="item in messages" :key="item.id" class="card">{{ item.title }}</view>
  </view>
</template>

<script>
import { request, requireLogin } from '../../common/api.js'
export default {
  data() {
    return { user: {}, todos: [], sheets: [], messages: [] }
  },
  computed: {
    roleText() { return (this.user.roles || []).map(item => item.name).join('、') },
    today() {
      const day = new Date().toISOString().slice(0, 10)
      return this.sheets.filter(item => item.work_date === day)
    },
    approved() { return this.sum('approved') },
    pending() { return this.sheets.filter(item => item.status === 'pending').length },
    rejected() { return this.sheets.filter(item => item.status === 'rejected').length }
  },
  async onShow() {
    requireLogin()
    this.user = (await request('/api/v1/auth/me')).data || {}
    this.todos = (await request('/api/v1/todos')).data || []
    this.sheets = ((await request('/api/v1/timesheets?page_size=100')).data || []).filter(item => item.user_id === this.user.id)
    this.messages = ((await request('/api/v1/notifications')).data || []).slice(0, 3)
  },
  methods: {
    sum(status) { return this.sheets.filter(item => item.status === status).reduce((total, item) => total + Number(item.hours || 0), 0) },
    go(url) { uni.navigateTo({ url }) },
    detail(id) { uni.navigateTo({ url: '/pages/detail/detail?id=' + id }) }
  }
}
</script>

<style>
.page { padding: 16px; display: flex; flex-direction: column; gap: 10px; }
.card { background: #fff; padding: 12px; border-radius: 8px; }
.muted { color: #667085; display: block; }
</style>
