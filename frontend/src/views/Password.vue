<template>
  <h2>修改密码</h2>
  <div class="card" style="max-width:420px">
    <div class="field"><label>原密码</label><input type="password" v-model="old_password" /></div>
    <div class="field"><label>新密码</label><input type="password" v-model="new_password" /></div>
    <div class="field"><label>确认新密码</label><input type="password" v-model="confirm_password" /></div>
    <p v-if="error" class="error">{{ error }}</p>
    <p v-if="notice" class="muted">{{ notice }}</p>
    <button class="primary" @click="save">保存</button>
  </div>
</template>
<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { api, clearSession } from '../api'
const router = useRouter()
const old_password = ref(''); const new_password = ref(''); const confirm_password = ref(''); const error = ref(''); const notice = ref('')
async function save() {
  error.value = ''; notice.value = ''
  if (!old_password.value || !new_password.value) { error.value = '请填写原密码和新密码'; return }
  if (new_password.value !== confirm_password.value) { error.value = '两次输入的新密码不一致'; return }
  try {
    await api('/api/v1/me/password', { method: 'POST', body: JSON.stringify({ old_password: old_password.value, new_password: new_password.value, confirm_password: confirm_password.value }) })
    notice.value = '密码已修改，请重新登录'
    clearSession()
    router.push('/login')
  } catch (e) { error.value = e.message }
}
</script>
