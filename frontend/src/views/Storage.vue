<template>
  <section class="panel split">
    <div>
      <button class="primary" @click="addType">新增存储类型</button>
      <div class="side-list">
        <button v-for="item in types" :key="item.id" :class="{ active: currentType?.id === item.id }" @click="currentType = item">
          {{ item.name }} <span class="muted">{{ item.adapter }}</span>
          <div class="muted">{{ item.status }}</div>
        </button>
      </div>
    </div>
    <div>
      <h3>存储配置</h3>
      <label>配置名称</label><input v-model="form.name" />
      <label>存储类型</label>
      <select v-model="form.storage_type_id"><option v-for="item in types" :key="item.id" :value="item.id">{{ item.name }}</option></select>
      <label>存储路径</label><input v-model="form.base_path" />
      <label>服务地址</label><input v-model="form.endpoint" />
      <label>Access Key</label><input v-model="form.access_key" />
      <label>Secret Key</label><input v-model="form.secret_key" type="password" placeholder="保存后不明文显示" />
      <div class="row">
        <button class="ghost" @click="test">测试连接</button>
        <button class="primary" @click="save">保存配置</button>
      </div>
      <p v-if="testMessage" :class="testOk ? 'ok' : 'error'">{{ testMessage }}</p>
      <table>
        <thead><tr><th>名称</th><th>路径</th><th>当前使用</th><th>密钥</th><th></th></tr></thead>
        <tbody>
          <tr v-for="row in configs" :key="row.id">
            <td>{{ row.name }}</td>
            <td>{{ row.base_path }}</td>
            <td>{{ row.is_active ? '当前使用' : '' }}</td>
            <td>{{ row.has_secret ? '已保存，不明文显示' : '未填写' }}</td>
            <td><button class="ghost" @click="activate(row.id)">设为当前写入位置</button></td>
          </tr>
        </tbody>
      </table>
      <h3>附件限制</h3>
      <label>单个文件大小上限（MB）</label><input v-model="limits.max_size_mb" />
      <label>每条记录附件数量上限</label><input v-model="limits.max_count" />
      <label>允许的文件格式</label><input v-model="extensions" />
      <div class="row">
        <button class="primary" @click="saveLimits">保存附件限制</button>
        <button class="ghost" @click="resetLimits">恢复默认值</button>
      </div>
      <p v-if="error" class="error">{{ error }}</p>
    </div>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { api } from '../api'

const types = ref([])
const configs = ref([])
const currentType = ref(null)
const limits = reactive({ max_size_mb: 20, max_count: 5 })
const extensions = ref('jpg,jpeg,png,gif,pdf,doc,docx,xls,xlsx,ppt,pptx,zip,rar,7z')
const form = reactive({ name: '', storage_type_id: '', base_path: '', endpoint: '', access_key: '', secret_key: '' })
const error = ref('')
const testMessage = ref('')
const testOk = ref(false)

async function load() {
  types.value = (await api('/api/v1/storage-types')).data || []
  configs.value = (await api('/api/v1/storage-configs')).data || []
  const body = (await api('/api/v1/settings/attachment-limits')).data || {}
  limits.max_size_mb = body.max_size_mb || 20
  limits.max_count = body.max_count || 5
  if (body.allowed_extensions) extensions.value = body.allowed_extensions.join(',')
  if (!form.storage_type_id && types.value[0]) form.storage_type_id = types.value[0].id
}
async function addType() {
  const name = prompt('存储类型名称')
  if (!name) return
  try { await api('/api/v1/storage-types', { method: 'POST', body: JSON.stringify({ name, adapter: 'custom' }) }); await load() } catch (e) { error.value = e.message }
}
async function test() {
  const body = await api('/api/v1/storage-configs/test', { method: 'POST', body: JSON.stringify(form) })
  testOk.value = Boolean(body.data.ok)
  testMessage.value = body.data.message
}
async function save() {
  error.value = ''
  try {
    await api('/api/v1/storage-configs', { method: 'POST', body: JSON.stringify({
      name: form.name, storage_type_id: form.storage_type_id, base_path: form.base_path,
      config: { endpoint: form.endpoint, access_key: form.access_key, secret_key: form.secret_key }
    }) })
    form.secret_key = ''
    await load()
  } catch (e) { error.value = e.message }
}
async function activate(id) {
  try { await api('/api/v1/storage-configs/' + id + '/activate', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function saveLimits() {
  try {
    await api('/api/v1/settings/attachment-limits', { method: 'PUT', body: JSON.stringify({
      max_size_mb: Number(limits.max_size_mb), max_count: Number(limits.max_count),
      allowed_extensions: extensions.value.split(',').map(item => item.trim()).filter(Boolean)
    }) })
  } catch (e) { error.value = e.message }
}
function resetLimits() {
  limits.max_size_mb = 20
  limits.max_count = 5
  extensions.value = 'jpg,jpeg,png,gif,pdf,doc,docx,xls,xlsx,ppt,pptx,zip,rar,7z'
}
onMounted(() => load().catch(e => { error.value = e.message }))
</script>
