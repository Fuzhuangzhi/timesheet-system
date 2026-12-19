<template>
  <view class="page">
    <view class="card">
      <text class="strong">{{ form.id ? '编辑工时' : '新增工时' }}</text>
      <picker mode="date" :value="form.work_date" @change="form.work_date = $event.detail.value">
        <view>工作日期：{{ form.work_date }}</view>
      </picker>
      <picker :range="projects" range-key="label" @change="onProject">
        <view>关联项目：{{ projectLabel || '请选择' }}</view>
      </picker>
      <input v-model="form.hours" type="digit" placeholder="工时（小时）" />
      <textarea v-model="form.description" placeholder="工作内容" />
      <view class="row">
        <button size="mini" @click="save(false)">保存草稿</button>
        <button size="mini" type="primary" @click="save(true)">提交审批</button>
        <button size="mini" v-if="form.id" @click="reset">取消</button>
      </view>
      <text class="error">{{ error }}</text>
      <text class="muted">{{ notice }}</text>
    </view>
    <text class="strong">我的申报记录</text>
    <view v-for="row in rows" :key="row.id" class="card" @click="detail(row)">
      <text>{{ row.work_date }} · {{ row.project_name }} · {{ row.hours }} 小时</text>
      <text>{{ statusText(row.status) }}{{ row.pending_change ? '（修改申请审批中）' : '' }}</text>
      <text class="muted small">创建：{{ row.created_by_name }} {{ fmt(row.created_at) }}　更新：{{ row.updated_by_name }} {{ fmt(row.updated_at) }}</text>
      <view class="row" @click.stop>
        <button size="mini" v-if="editable(row)" @click="edit(row)">编辑</button>
        <button size="mini" v-if="editable(row)" @click="submit(row)">提交</button>
        <button size="mini" v-if="row.status === 'pending'" @click="withdraw(row)">撤回</button>
        <button size="mini" v-if="editable(row)" @click="remove(row)">删除</button>
        <button size="mini" v-if="row.status === 'approved'" @click="startChange(row)">申请修改</button>
      </view>
    </view>
    <button v-if="hasMore" @click="loadMore">加载更多</button>
    <view v-if="change" class="card">
      <text class="strong">修改申请：{{ change.row.work_date }} {{ change.row.project_name }}</text>
      <input v-model="change.hours" type="digit" placeholder="修改后工时" />
      <textarea v-model="change.description" placeholder="修改后工作内容" />
      <textarea v-model="change.reason" placeholder="修改原因（必填）" />
      <view class="row">
        <button size="mini" type="primary" @click="submitChange">提交申请</button>
        <button size="mini" @click="change = null">取消</button>
      </view>
    </view>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
const STATUS = { draft: '草稿', pending: '审批中', approved: '已通过', rejected: '已驳回' }
function today() { return new Date().toISOString().slice(0, 10) }
export default {
  data() {
    return {
      projects: [],
      rows: [],
      page: 1,
      total: 0,
      meId: null,
      form: { id: null, work_date: today(), project_id: null, hours: '8', description: '' },
      change: null,
      error: '',
      notice: ''
    }
  },
  computed: {
    projectLabel() {
      const p = this.projects.find(x => x.id === this.form.project_id)
      return p ? p.label : ''
    },
    hasMore() { return this.rows.length < this.total }
  },
  async onShow() {
    try {
      this.meId = ((await request('/api/v1/auth/me')).data || {}).id
      const body = await request('/api/v1/timesheets/selectable-projects')
      this.projects = (body.data || []).map(p => ({ ...p, label: (p.code ? p.code + ' ' : '') + p.name }))
    } catch (e) { this.error = e.message }
    this.page = 1
    await this.load(true)
  },
  methods: {
    statusText(s) { return STATUS[s] || s },
    fmt(v) { return v ? String(v).replace('T', ' ').slice(0, 16) : '' },
    editable(row) { return ['draft', 'rejected'].includes(row.status) },
    async load(reset) {
      try {
        const q = '/api/v1/timesheets?page=' + this.page + '&page_size=20' + (this.meId ? '&user_id=' + this.meId : '')
        const body = await request(q)
        const data = (body.data || []).filter(r => !this.meId || r.user_id === this.meId)
        this.rows = reset ? data : this.rows.concat(data)
        this.total = body.meta ? body.meta.total : data.length
      } catch (e) { this.error = e.message }
    },
    async loadMore() { this.page++; await this.load(false) },
    onProject(e) { this.form.project_id = this.projects[e.detail.value].id },
    reset() { this.form = { id: null, work_date: today(), project_id: null, hours: '8', description: '' } },
    validate(f) {
      if (!f.project_id) return '请选择关联项目'
      if (!f.work_date) return '请选择工作日期'
      const h = Number(f.hours)
      if (!h || h <= 0) return '工时必须大于 0'
      if (h > 24) return '单条工时不能超过 24 小时'
      return ''
    },
    async save(submit) {
      this.error = this.validate(this.form)
      this.notice = ''
      if (this.error) return
      const body = { project_id: this.form.project_id, work_date: this.form.work_date, hours: Number(this.form.hours), description: this.form.description, submit: submit && !this.form.id }
      try {
        let saved
        if (this.form.id) {
          saved = (await request('/api/v1/timesheets/' + this.form.id, 'PUT', body)).data
          if (submit) await request('/api/v1/timesheets/' + this.form.id + '/submit', 'POST', {})
        } else {
          saved = (await request('/api/v1/timesheets', 'POST', body)).data
        }
        this.notice = submit ? '已提交审批' : '草稿已保存，可在详情中上传附件'
        if (!submit && saved) this.form.id = saved.id
        else this.reset()
        this.page = 1
        await this.load(true)
      } catch (e) { this.error = e.message }
    },
    edit(row) {
      this.form = { id: row.id, work_date: row.work_date, project_id: row.project_id, hours: String(row.hours), description: row.description || '' }
    },
    detail(row) { uni.navigateTo({ url: '/pages/detail/detail?id=' + row.id }) },
    async submit(row) {
      try { await request('/api/v1/timesheets/' + row.id + '/submit', 'POST', {}); this.page = 1; await this.load(true) } catch (e) { this.error = e.message }
    },
    async withdraw(row) {
      try { await request('/api/v1/timesheets/' + row.id + '/withdraw', 'POST', {}); this.page = 1; await this.load(true) } catch (e) { this.error = e.message }
    },
    remove(row) {
      uni.showModal({
        title: '删除草稿',
        content: '确认删除这条工时？',
        success: async (res) => {
          if (!res.confirm) return
          try { await request('/api/v1/timesheets/' + row.id, 'DELETE'); this.page = 1; await this.load(true) } catch (e) { this.error = e.message }
        }
      })
    },
    startChange(row) { this.change = { row, hours: String(row.hours), description: row.description || '', reason: '' } },
    async submitChange() {
      this.error = ''
      if (!this.change.reason.trim()) { this.error = '修改原因必填'; return }
      try {
        await request('/api/v1/timesheets/' + this.change.row.id + '/change-request', 'POST', { hours: Number(this.change.hours), description: this.change.description, reason: this.change.reason })
        this.change = null
        this.page = 1
        await this.load(true)
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.card { background: #fff; padding: 12px; border-radius: 8px; display: flex; flex-direction: column; gap: 8px; }
.row { display: flex; gap: 8px; flex-wrap: wrap; }
.strong { font-weight: bold; }
.muted { color: #64748b; }
.error { color: #b42318; }
.small { font-size: 12px; }
</style>
