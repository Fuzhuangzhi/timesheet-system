<template>
  <section class="panel">
    <div class="tabs">
      <button class="active">按天填报</button>
      <button @click="$router.push('/timesheets/week')">按周填报</button>
    </div>
    <div class="split">
      <form novalidate @submit.prevent="save(false)">
        <label>工作日期</label>
        <input v-model="form.work_date" type="date" required />
        <label>关联项目</label>
        <select v-model="form.project_id" required>
          <option disabled value="">请选择项目</option>
          <option v-for="item in projects" :key="item.id" :value="item.id">{{ item.code }} {{ item.name }}</option>
        </select>
        <p class="muted">只列出你参与、进行中，且在你的数据权限范围内的项目。</p>
        <label>工时</label>
        <input v-model="form.hours" type="number" min="0.5" max="24" step="0.5" required />
        <label>工作内容</label>
        <textarea v-model="form.description" rows="4"></textarea>
        <label>附件</label>
        <input type="file" @change="file = $event.target.files[0]" />
        <p class="muted">单个文件不超过 {{ limits.max_size_mb || 20 }}MB，每条最多 {{ limits.max_count || 5 }} 个。</p>
        <p v-if="error" class="error">{{ error }}</p>
        <div class="row">
          <button class="ghost" type="submit" :disabled="busy">保存草稿</button>
          <button class="primary" type="button" :disabled="busy" @click="save(true)">提交审批</button>
        </div>
      </form>
      <aside class="panel">
        <h3>本日已申报</h3>
        <p>{{ dayHours }} 小时</p>
        <h3>审批说明</h3>
        <p class="muted">提交后按当前启用的审批流程流转。0 级流程提交后直接通过。</p>
      </aside>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { api } from '../api'
import { rows } from '../list'
import { currentUser } from '../session'

const projects = ref([])
const sheets = ref([])
const limits = ref({})
const file = ref(null)
const error = ref('')
const busy = ref(false)
const form = reactive({ work_date: new Date().toISOString().slice(0, 10), project_id: '', hours: '8', description: '' })
const dayHours = computed(() => sheets.value.filter(row => row.work_date === form.work_date && row.status !== 'rejected').reduce((sum, row) => sum + Number(row.hours || 0), 0))

async function load() {
  projects.value = (await api('/api/v1/timesheets/selectable-projects')).data || []
  const mine = currentUser().id
  sheets.value = (await rows('/api/v1/timesheets')).filter(row => row.user_id === mine)
  limits.value = (await api('/api/v1/attachments/limits')).data || {}
}

async function save(submit) {
  error.value = ''
  if (!form.project_id) { error.value = '工时申报必须关联项目'; return }
  const hours = Number(form.hours)
  if (!(hours > 0) || hours > 24) { error.value = '单条工时必须大于 0 且不超过 24 小时'; return }
  busy.value = true
  try {
    const body = await api('/api/v1/timesheets', { method: 'POST', body: JSON.stringify({ ...form, hours: Number(form.hours), submit }) })
    if (file.value) {
      const data = new FormData()
      data.append('file', file.value)
      await api('/api/v1/timesheets/' + body.data.id + '/attachments', { method: 'POST', body: data })
    }
    form.description = ''
    await load()
  } catch (e) { error.value = e.message }
  finally { busy.value = false }
}
onMounted(() => load().catch(e => { error.value = e.message }))
</script>
