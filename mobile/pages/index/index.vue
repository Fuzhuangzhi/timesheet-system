<template>
  <view class="page">
    <view class="hero">
      <text class="hello">你好，{{ user.nickname || user.name || user.login_name }}</text>
      <text class="sub">{{ user.department_name || '' }}</text>
    </view>
    <view class="stats">
      <view class="stat"><text class="muted">本周已通过</text><text class="num">{{ week.approved }}</text></view>
      <view class="stat"><text class="muted">审批中</text><text class="num">{{ week.pending }}</text></view>
      <view class="stat"><text class="muted">被驳回</text><text class="num warn">{{ week.rejected }}</text></view>
    </view>
    <text class="muted">本周申报概况 {{ weekStart }} 至 {{ weekEnd }}，单位：小时</text>
    <view class="week">
      <view v-for="d in days" :key="d.date" class="day">
        <text>{{ d.label }}</text>
        <text class="num">{{ d.hours }}</text>
        <text class="muted">{{ d.status }}</text>
      </view>
    </view>
    <button type="primary" @click="go('/pages/timesheet/timesheet')">申报工时</button>
    <view class="card">
      <text class="title">我的申报</text>
      <view class="filters"><text class="title">筛选</text>
        <picker :range="statusLabels" @change="statusIndex = Number($event.detail.value)"><text>{{ statusLabels[statusIndex] }}</text></picker>
        <picker mode="date" @change="from = $event.detail.value"><text>{{ from || '开始日期' }}</text></picker>
        <picker mode="date" @change="to = $event.detail.value"><text>{{ to || '结束日期' }}</text></picker>
        <text @click="statusIndex = 0; from = ''; to = ''">重置</text>
      </view>
      <view v-for="row in visibleMine" :key="row.id" class="item" @click="open(row.id)">
        <view>
          <text>{{ row.project_name }} · {{ row.work_date }} · {{ row.hours }} 小时</text>
          <text class="muted">{{ row.description }}</text>
          <text class="muted">创建：{{ row.created_by_name || '' }} {{ fmt(row.created_at) }}</text>
          <text class="muted">更新：{{ row.updated_by_name || '' }} {{ fmt(row.updated_at) }}</text>
          <text v-if="row.status === 'rejected'" class="error">驳回原因：{{ rejectReason(row) }}</text>
        </view>
        <text>{{ statusText(row.status) }}</text>
      </view>
      <text v-if="!mine.length" class="muted">还没有申报记录</text>
      <button v-if="rejected" size="mini" @click="open(rejected.id)">修改后重新提交</button>
    </view>
    <view class="card" v-if="todos.length">
      <text class="title">待办 {{ todos.length }} 条</text>
      <view v-for="item in todos.slice(0, 3)" :key="item.id" @click="openTodo(item)">
        <text>{{ typeName(item.type) }}：{{ item.timesheet && item.timesheet.project_name }} {{ item.timesheet && item.timesheet.work_date }}</text>
      </view>
    </view>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
const TYPES = { approval: '待审批', rejected: '被驳回', assignee: '待指定审批人', change: '修改申请' }
const STATUS = { draft: '草稿', pending: '审批中', approved: '已通过', rejected: '已驳回' }
function ymd(d) {
  const p = n => String(n).padStart(2, '0')
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate())
}
export default {
  data() {
    return { todos: [], user: {}, error: '', mine: [], days: [], weekStart: '', weekEnd: '', week: { approved: 0, pending: 0, rejected: 0 }, statusIndex: 0, from: '', to: '', statusLabels: ['全部状态', '草稿', '审批中', '已通过', '已驳回'], statusValues: ['', 'draft', 'pending', 'approved', 'rejected'] }
  },
  computed: {
    visibleMine() {
      const status = this.statusValues[this.statusIndex]
      return this.mine.filter(r => (!status || r.status === status) && (!this.from || r.work_date >= this.from) && (!this.to || r.work_date <= this.to))
    },
    rejected() { return this.mine.find(r => r.status === 'rejected') }
  },
  async onShow() {
    try {
      this.user = (await request('/api/v1/auth/me')).data || {}
      this.todos = (await request('/api/v1/todos')).data || []
      const body = await request('/api/v1/timesheets?page=1&page_size=100' + (this.user.id ? '&user_id=' + this.user.id : ''))
      const rows = (Array.isArray(body.data) ? body.data : []).filter(r => !this.user.id || r.user_id === this.user.id)
      this.mine = rows.slice().sort((a, b) => String(b.work_date).localeCompare(String(a.work_date))).slice(0, 8)
      this.buildWeek(rows)
    } catch (e) { this.error = e.message }
  },
  methods: {
    fmt(value) {
      if (!value) return ''
      const text = String(value)
      const d = new Date(/Z$|[+-]\d\d:?\d\d$/.test(text) ? text : text + 'Z')
      if (Number.isNaN(d.getTime())) return text.replace('T', ' ').slice(0, 19)
      const bj = new Date(d.getTime() + 8 * 3600 * 1000)
      const p = n => String(n).padStart(2, '0')
      return bj.getUTCFullYear() + '-' + p(bj.getUTCMonth() + 1) + '-' + p(bj.getUTCDate()) + ' ' + p(bj.getUTCHours()) + ':' + p(bj.getUTCMinutes())
    },
    typeName(t) { return TYPES[t] || t },
    statusText(s) { return STATUS[s] || s },
    rejectReason(row) {
      const rec = (row.records || []).filter(r => r.action === 'reject').pop()
      return (rec && rec.comment) || row.reject_reason || ''
    },
    buildWeek(rows) {
      const now = new Date()
      const monday = new Date(now)
      monday.setDate(now.getDate() - ((now.getDay() + 6) % 7))
      const labels = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
      const days = []
      const sum = { approved: 0, pending: 0, rejected: 0 }
      for (let i = 0; i < 7; i++) {
        const d = new Date(monday)
        d.setDate(monday.getDate() + i)
        const date = ymd(d)
        const list = rows.filter(r => r.work_date === date)
        const hours = list.reduce((n, r) => n + Number(r.hours || 0), 0)
        list.forEach(r => { if (sum[r.status] != null) sum[r.status] += Number(r.hours || 0) })
        days.push({ date, label: labels[i], hours: hours ? hours.toFixed(1) : '0', status: list.length ? this.statusText(list[0].status) : '' })
      }
      this.days = days
      this.weekStart = days[0].date
      this.weekEnd = days[6].date
      this.week = { approved: sum.approved.toFixed(1), pending: sum.pending.toFixed(1), rejected: sum.rejected.toFixed(1) }
    },
    go(url) { uni.navigateTo({ url, fail: () => uni.switchTab({ url }) }) },
    open(id) { uni.navigateTo({ url: '/pages/detail/detail?id=' + id }) },
    openTodo(item) { if (item.target_id) this.open(item.target_id) }
  }
}
</script>

<style>
.page { padding: 16px; display: flex; flex-direction: column; gap: 12px; background: #f5f7fb; }
.hero { background: #2F80ED; color: #fff; padding: 16px; border-radius: 10px; display: flex; flex-direction: column; gap: 4px; }
.hello { font-size: 18px; font-weight: 600; }
.sub { opacity: .85; }
.stats, .week { display: flex; gap: 8px; }
.stat, .day { flex: 1; background: #fff; border-radius: 8px; padding: 8px; display: flex; flex-direction: column; align-items: center; gap: 2px; }
.num { font-size: 18px; font-weight: 600; }
.warn { color: #b42318; }
.card { background: #fff; padding: 12px; border-radius: 8px; display: flex; flex-direction: column; gap: 8px; }
.item { display: flex; justify-content: space-between; gap: 8px; border-top: 1px solid #eef1f6; padding-top: 8px; }
.title { font-weight: 600; }
.filters { display: flex; gap: 8px; flex-wrap: wrap; font-size: 12px; }
.muted { color: #667085; font-size: 12px; }
.error { color: #b42318; }
</style>
