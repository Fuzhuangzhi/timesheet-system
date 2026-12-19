<template>
  <view class="page">
    <view class="row">
      <button size="mini" @click="batchApprove">批量通过（{{ selected.length }}）</button>
    </view>
    <view v-for="item in rows" :key="item.id" class="card">
      <view class="row">
        <checkbox :checked="selected.includes(item.id)" @click="toggle(item.id)" />
        <text class="strong">{{ item.user_name }} · {{ item.project_name }}</text>
      </view>
      <text>{{ item.work_date }} · {{ item.hours }} 小时{{ item.pending_change ? ' · 修改申请' : '' }}</text>
      <text>{{ item.description }}</text>
      <text v-if="item.is_overdue" class="error">已超时</text>
      <view class="row">
        <button size="mini" type="primary" @click="approve(item)">通过</button>
        <button size="mini" @click="startReject(item)">驳回</button>
        <button size="mini" @click="detail(item)">详情</button>
      </view>
    </view>
    <text v-if="!rows.length" class="muted">暂无待审批记录</text>
    <view v-if="rejecting" class="card">
      <text class="strong">驳回原因（必填）</text>
      <textarea v-model="reason" placeholder="请填写驳回原因" />
      <view class="row">
        <button size="mini" @click="confirmReject">确认驳回</button>
        <button size="mini" @click="rejecting = null">取消</button>
      </view>
    </view>
    <text class="error">{{ error }}</text>
    <text class="muted">{{ notice }}</text>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
export default {
  data() { return { rows: [], selected: [], rejecting: null, reason: '', error: '', notice: '' } },
  onShow() { this.load() },
  methods: {
    async load() {
      this.error = ''
      this.selected = []
      try { this.rows = (await request('/api/v1/approvals/pending')).data || [] } catch (e) { this.error = e.message }
    },
    toggle(id) { this.selected = this.selected.includes(id) ? this.selected.filter(x => x !== id) : [...this.selected, id] },
    detail(item) { uni.navigateTo({ url: '/pages/detail/detail?id=' + item.id }) },
    async approve(item) {
      try { await request('/api/v1/approvals/' + item.id + '/approve', 'POST', { comment: '', version: item.version }); await this.load() } catch (e) { this.error = e.message }
    },
    startReject(item) { this.rejecting = item; this.reason = '' },
    async confirmReject() {
      this.error = ''
      if (!this.reason.trim()) { this.error = '驳回原因必填'; return }
      try {
        await request('/api/v1/approvals/' + this.rejecting.id + '/reject', 'POST', { reason: this.reason, version: this.rejecting.version })
        this.rejecting = null
        await this.load()
      } catch (e) { this.error = e.message }
    },
    async batchApprove() {
      if (!this.selected.length) { this.error = '请先勾选记录'; return }
      try {
        const body = await request('/api/v1/approvals/batch-approve', 'POST', { ids: this.selected })
        this.notice = '已通过 ' + body.data.processed + ' 条'
        await this.load()
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.card { background: #fff; padding: 12px; border-radius: 8px; display: flex; flex-direction: column; gap: 6px; }
.row { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
.strong { font-weight: bold; }
.muted { color: #64748b; }
.error { color: #b42318; }
</style>
