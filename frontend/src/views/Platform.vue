<template>
  <section class="panel" style="margin:24px">
    <div class="row">
      <h2>平台租户管理</h2>
      <button class="ghost" @click="logout">退出登录</button>
    </div>
    <p class="muted">平台侧开通和停用租户。租户内管理员不能进入本页。</p>
    <div class="row">
      <input v-model="form.code" placeholder="租户标识" />
      <input v-model="form.name" placeholder="租户名称" />
      <input v-model="form.admin_login" placeholder="管理员账号" />
      <input v-model="form.admin_password" placeholder="初始密码" />
      <button class="primary" @click="create">开通租户</button>
    </div>
    <p v-if="error" class="error">{{ error }}</p>
    <table>
      <thead><tr><th>租户标识</th><th>名称</th><th>状态</th><th>创建人</th><th>创建时间</th><th>更新人</th><th>更新时间</th><th></th></tr></thead>
      <tbody>
        <tr v-for="row in tenants" :key="row.id">
          <td>{{ row.code }}</td>
          <td>{{ row.name }}</td>
          <td>{{ row.status === 'disabled' ? '已停用' : '启用' }}</td>
          <td>{{ row.created_by_name }}</td>
          <td>{{ row.created_at }}</td>
          <td>{{ row.updated_by_name }}</td>
          <td>{{ row.updated_at }}</td>
          <td>
            <button class="ghost" @click="setStatus(row, row.status === 'disabled' ? 'enable' : 'disable')">{{ row.status === 'disabled' ? '启用' : '停用' }}</button>
          </td>
        </tr>
      </tbody>
    </table>
  </section>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api, clearSession } from '../api'

const router = useRouter()
const tenants = ref([])
const error = ref('')
const form = reactive({ code: '', name: '', admin_login: 'admin', admin_password: 'Admin@123' })

async function load() {
  try { tenants.value = (await api('/api/v1/platform/tenants')).data || [] } catch (e) { error.value = e.message }
}
async function create() {
  error.value = ''
  try { await api('/api/v1/platform/tenants', { method: 'POST', body: JSON.stringify(form) }); await load() } catch (e) { error.value = e.message }
}
async function setStatus(row, action) {
  if (action === 'disable' && !confirm('停用后该租户用户不能登录。确认停用？')) return
  try { await api('/api/v1/platform/tenants/' + row.id + '/' + action, { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
function logout() { clearSession(); router.push('/login') }
onMounted(load)
</script>
