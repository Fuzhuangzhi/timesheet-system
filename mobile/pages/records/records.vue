<template>
  <view class="page">
    <button @click="filter = !filter">筛选</button>
    <view v-if="filter">
      <input v-model="status" placeholder="状态 draft/pending/approved/rejected" />
      <input v-model="start" placeholder="开始日期" />
      <input v-model="end" placeholder="结束日期" />
    </view>
    <button @click="goFill">申报工时</button>
    <button @click="doExport">导出</button>
    <button @click="doImport">导入</button>
    <button @click="doDelete">批量删除已选草稿</button>
    <button @click="doUpdate">批量修改已选草稿工时</button>
    <text class="muted">{{ notice }}</text>
    <button v-if="errorJob" @click="downloadErrors">下载错误详情</button>
    <view v-for="item in visible" :key="item.id" class="card" @click="detail(item.id)">
      <checkbox :checked="selected.includes(item.id)" @click.stop="toggle(item.id)" />
      <text>{{ item.work_date }} {{ item.project_code }} {{ item.hours }} 小时</text>
      <text>{{ item.status }}</text>
      <text class="muted">创建 {{ item.created_by_name }} {{ item.created_at }}</text>
      <text class="muted">更新 {{ item.updated_by_name }} {{ item.updated_at }}</text>
      <button v-if="item.status === 'rejected'" @click.stop="goFill">修改后重新提交</button>
    </view>
  </view>
</template>

<script>
import { request, requireLogin } from '../../common/api.js'
import { batchDelete, batchUpdate, exportList, importList } from '../../common/list.js'
export default {
  data() { return { rows: [], filter: false, status: '', start: '', end: '', selected: [], notice: '', errorJob: null, userId: null } },
  computed: {
    visible() {
      return this.rows.filter(item => {
        if (this.status && item.status !== this.status) return false
        if (this.start && item.work_date < this.start) return false
        if (this.end && item.work_date > this.end) return false
        return true
      })
    }
  },
  async onShow() {
    requireLogin()
    const me = (await request('/api/v1/auth/me')).data || {}
    this.userId = me.id
    this.rows = ((await request('/api/v1/timesheets?page_size=100')).data || []).filter(item => item.user_id === this.userId)
  },
  methods: {
    detail(id) { uni.navigateTo({ url: '/pages/detail/detail?id=' + id }) },
    goFill() { uni.navigateTo({ url: '/pages/timesheet/timesheet' }) },
    toggle(id) {
      this.selected = this.selected.includes(id) ? this.selected.filter(item => item !== id) : [...this.selected, id]
    },
    async doExport() {
      try { await exportList('timesheets') } catch (e) { this.notice = e.message }
    },
    async doImport() {
      this.notice = ''
      this.errorJob = null
      try {
        const body = await importList('timesheets')
        this.notice = body.data.message
        this.errorJob = body.data.has_errors ? body.data.job_id : null
        this.onShow()
      } catch (e) { this.notice = e.message }
    },
    downloadErrors() {
      uni.downloadFile({
        url: 'http://127.0.0.1:8080/api/v1/lists/timesheets/import/' + this.errorJob + '/errors',
        header: { Authorization: 'Bearer ' + uni.getStorageSync('token') }
      })
    },
    async doDelete() {
      const drafts = this.visible.filter(item => this.selected.includes(item.id) && item.status === 'draft')
      if (!drafts.length) { this.notice = '请先选择要删除的草稿'; return }
      uni.showModal({
        title: '确认批量删除',
        content: drafts.map(item => item.work_date + ' ' + item.hours + ' 小时').join('、'),
        success: async (res) => {
          if (!res.confirm) return
          const body = await batchDelete('timesheets', drafts.map(item => item.id))
          this.notice = '已处理 ' + body.data.processed + ' 条，未处理 ' + body.data.unprocessed + ' 条'
          this.selected = []
          this.onShow()
        }
      })
    },
    doUpdate() {
      const drafts = this.visible.filter(item => this.selected.includes(item.id) && item.status === 'draft')
      if (!drafts.length) { this.notice = '请先选择要修改的草稿'; return }
      uni.showModal({
        title: '批量修改工时',
        editable: true,
        placeholderText: '输入新的工时，例如 2',
        success: async (res) => {
          if (!res.confirm) return
          const hours = Number(res.content)
          if (!(hours > 0) || hours > 24) { this.notice = '工时必须大于 0 且不超过 24'; return }
          try {
            const body = await batchUpdate('timesheets', drafts.map(item => item.id), { hours })
            this.notice = '已处理 ' + body.data.processed + ' 条，未处理 ' + body.data.unprocessed + ' 条'
            this.selected = []
            this.onShow()
          } catch (e) { this.notice = e.message }
        }
      })
    }
  }
}
</script>

<style>
.page { padding: 16px; display: flex; flex-direction: column; gap: 10px; }
.card { background: #fff; padding: 12px; border-radius: 8px; }
.muted { color: #667085; display: block; }
</style>
