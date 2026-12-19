<template>
  <view class="page">
    <view class="tabs">
      <text :class="{ active: group === 'user' }" @click="change('user')">按人员</text>
      <text :class="{ active: group === 'project' }" @click="change('project')">按项目</text>
      <text :class="{ active: group === 'department' }" @click="change('department')">按部门</text>
      <text :class="{ active: group === 'date' }" @click="change('date')">按日期</text>
    </view>
    <input v-model="start" placeholder="开始日期" />
    <input v-model="end" placeholder="结束日期" />
    <button @click="load">查询</button>
    <label><checkbox :checked="includePending" @click="togglePending" /> 包含审批中</label>
    <text class="muted">默认只统计已通过工时。</text>
    <view v-for="item in rows" :key="item.key" class="card">
      <text>{{ item.label }}</text>
      <text>已通过 {{ item.approved_hours }} · 审批中 {{ item.pending_hours }} · 计入 {{ item.hours }}</text>
    </view>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request, requireLogin } from '../../common/api.js'
export default {
  data() { return { group: 'user', includePending: false, start: '', end: '', rows: [], error: '' } },
  onShow() { requireLogin(); this.load() },
  methods: {
    change(group) { this.group = group; this.load() },
    togglePending() { this.includePending = !this.includePending; this.load() },
    async load() {
      this.error = ''
      const path = this.group === 'project' ? 'by-project' : this.group === 'department' ? 'by-department' : this.group === 'date' ? 'by-date' : 'by-user'
      const query = ['include_pending=' + this.includePending]
      if (this.start) query.push('start_date=' + this.start)
      if (this.end) query.push('end_date=' + this.end)
      try {
        this.rows = (await request('/api/v1/statistics/' + path + '?' + query.join('&'))).data || []
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 16px; }
.tabs { display: flex; gap: 16px; margin-bottom: 12px; }
.active { color: #2f80ed; }
.card { background: #fff; padding: 12px; margin-bottom: 12px; }
.muted { color: #667085; display: block; }
.error { color: #b42318; }
</style>
