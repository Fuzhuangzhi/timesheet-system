<template>
  <view class="page">
    <view class="tabs">
      <text v-for="t in types" :key="t.key" :class="{ on: type === t.key }" @click="type = t.key; load()">{{ t.label }}</text>
    </view>
    <view v-for="item in rows" :key="item.id" class="card" @click="open(item)">
      <text class="strong">{{ typeName(item.type) }}</text>
      <text v-if="item.timesheet">{{ item.timesheet.user_name }} · {{ item.timesheet.project_name }}</text>
      <text v-if="item.timesheet">{{ item.timesheet.work_date }} · {{ item.timesheet.hours }} 小时 · {{ statusText(item.timesheet.status) }}</text>
      <text v-if="item.is_overdue" class="error">已超时</text>
    </view>
    <text v-if="!rows.length" class="muted">暂无待办</text>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
const TYPES = { approval: '待审批', rejected: '被驳回', assignee: '待指定审批人', change: '修改申请' }
const STATUS = { draft: '草稿', pending: '审批中', approved: '已通过', rejected: '已驳回' }
export default {
  data() {
    return {
      type: '',
      types: [{ key: '', label: '全部' }, { key: 'approval', label: '待审批' }, { key: 'rejected', label: '被驳回' }, { key: 'assignee', label: '待指定审批人' }],
      rows: [],
      error: ''
    }
  },
  onShow() { this.load() },
  methods: {
    typeName(t) { return TYPES[t] || t },
    statusText(s) { return STATUS[s] || s || '' },
    async load() {
      this.error = ''
      try { this.rows = (await request('/api/v1/todos' + (this.type ? '?type=' + this.type : ''))).data || [] } catch (e) { this.error = e.message }
    },
    open(item) {
      if (item.type === 'approval') uni.switchTab({ url: '/pages/approval/approval' })
      else if (item.target_id) uni.navigateTo({ url: '/pages/detail/detail?id=' + item.target_id })
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.tabs { display: flex; gap: 14px; flex-wrap: wrap; }
.tabs .on { color: #1f6f8b; font-weight: bold; }
.card { background: #fff; padding: 12px; border-radius: 8px; display: flex; flex-direction: column; gap: 4px; }
.strong { font-weight: bold; }
.muted { color: #64748b; }
.error { color: #b42318; }
</style>
