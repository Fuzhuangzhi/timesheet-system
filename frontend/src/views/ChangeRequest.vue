<template>
  <section class="panel" v-if="sheet">
    <h2>已通过记录修改申请</h2>
    <div class="split">
      <div>
        <h3>原内容</h3>
        <p>日期 {{ sheet.work_date }}</p>
        <p>项目 {{ sheet.project_code }} {{ sheet.project_name }}</p>
        <p>工时 {{ sheet.hours }}</p>
        <p>内容 {{ sheet.description }}</p>
      </div>
      <div>
        <h3>修改后</h3>
        <label>工作日期</label><input v-model="form.work_date" type="date" />
        <label>关联项目</label>
        <select v-model="form.project_id">
          <option v-for="item in projects" :key="item.id" :value="item.id">{{ item.code }} {{ item.name }}</option>
        </select>
        <label>工时</label><input v-model="form.hours" />
        <label>工作内容</label><textarea v-model="form.description"></textarea>
        <label>修改原因</label><textarea v-model="form.reason" required></textarea>
        <p v-if="changed" class="muted">已修改的内容将重新走审批。审批通过前，统计仍按原记录计算。</p>
        <p v-if="error" class="error">{{ error }}</p>
        <button class="primary" @click="submit">提交修改申请</button>
      </div>
    </div>
    <h3>原审批记录</h3>
    <ul><li v-for="(item, index) in sheet.records || []" :key="index">{{ item.action }} {{ item.comment }} {{ item.created_at }}</li></ul>
  </section>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'

const route = useRoute()
const router = useRouter()
const sheet = ref(null)
const projects = ref([])
const error = ref('')
const form = reactive({ project_id: '', work_date: '', hours: '', description: '', reason: '' })
const changed = computed(() => sheet.value && (String(form.hours) !== String(sheet.value.hours) || form.description !== (sheet.value.description || '') || form.work_date !== sheet.value.work_date))

onMounted(async () => {
  try {
    sheet.value = (await api('/api/v1/timesheets/' + route.params.id)).data
    projects.value = (await api('/api/v1/timesheets/selectable-projects')).data || []
    form.project_id = sheet.value.project_id
    form.work_date = sheet.value.work_date
    form.hours = sheet.value.hours
    form.description = sheet.value.description || ''
  } catch (e) { error.value = e.message }
})

async function submit() {
  error.value = ''
  if (!form.reason.trim()) { error.value = '修改原因必填'; return }
  try {
    await api('/api/v1/timesheets/' + route.params.id + '/change-request', { method: 'POST', body: JSON.stringify({ ...form, hours: Number(form.hours) }) })
    router.push('/my-timesheets')
  } catch (e) { error.value = e.message }
}
</script>
