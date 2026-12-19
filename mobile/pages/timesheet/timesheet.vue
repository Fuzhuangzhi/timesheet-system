<template>
  <view class="page">
    <picker :range="projects" range-key="label" @change="onProject">
      <view>{{ projectName || '选择项目' }}</view>
    </picker>
    <text class="muted">只列出进行中、本人参与且在数据范围内的项目</text>
    <input v-model="workDate" placeholder="日期 YYYY-MM-DD" />
    <input v-model="hours" placeholder="工时" />
    <input v-model="description" placeholder="工作内容" />
    <button @click="chooseFile">选择附件</button>
    <text>{{ fileName }}</text>
    <text class="muted">提交后按当前审批流程处理，并发送站内消息。</text>
    <button @click="save(false)">保存草稿</button>
    <button type="primary" @click="save(true)">提交审批</button>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
export default {
  data() {
    return { projects: [], projectId: null, projectName: '', workDate: '', hours: '', description: '', fileName: '', error: '' }
  },
  async onShow() {
    const body = await request('/api/v1/timesheets/selectable-projects')
    this.projects = (body.data || []).map(item => ({ ...item, label: item.code + ' ' + item.name }))
    if (!this.workDate) this.workDate = new Date().toISOString().slice(0, 10)
  },
  methods: {
    onProject(e) {
      const row = this.projects[e.detail.value]
      this.projectId = row.id
      this.projectName = row.label
    },
    chooseFile() {
      uni.chooseImage({
        count: 1,
        success: (res) => { this.filePath = res.tempFilePaths[0]; this.fileName = '已选择图片' }
      })
    },
    async save(submit) {
      this.error = ''
      if (!this.projectId) { this.error = '工时申报必须关联项目'; return }
      try {
        const saved = await request('/api/v1/timesheets', 'POST', {
          project_id: this.projectId, work_date: this.workDate, hours: Number(this.hours), description: this.description, submit
        })
        if (this.filePath) {
          await new Promise((resolve, reject) => {
            uni.uploadFile({
              url: 'http://127.0.0.1:8080/api/v1/timesheets/' + saved.data.id + '/attachments',
              filePath: this.filePath,
              name: 'file',
              header: {
                Authorization: 'Bearer ' + uni.getStorageSync('token'),
                'X-Client': 'app'
              },
              success: (res) => {
                if (res.statusCode >= 400) reject(new Error('附件上传失败'))
                else resolve(res)
              },
              fail: reject
            })
          })
        }
        uni.showToast({ title: submit ? '已提交' : '已保存' })
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.muted { color: #667085; }
.error { color: #b42318; }
</style>
