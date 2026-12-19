<template>
  <div class="login-page">
    <section class="login-hero">
      <p>企业技术人员工时管理系统</p>
      <h1>工时申报有流程，<br />每一条都可追溯。</h1>
      <p>PC、APP 和企业微信小程序三端数据一致，按权限查看记录。</p>
    </section>
    <section class="login-panel">
      <form class="card" @submit.prevent="submit">
        <h2>登录</h2>
        <div class="tabs" v-if="!platform">
          <button type="button" :class="{ active: mode === 'password' }" @click="mode = 'password'">用户名密码</button>
          <button type="button" :class="{ active: mode === 'wechat' }" @click="mode = 'wechat'">微信扫码</button>
          <button type="button" :class="{ active: mode === 'sms' }" @click="mode = 'sms'">手机号</button>
        </div>
        <template v-if="!platform">
          <label>租户标识</label>
          <input v-model="tenant" placeholder="例如 demo" required />
        </template>
        <template v-if="platform || mode === 'password'">
          <label>用户名</label>
          <input v-model="loginName" />
          <label>密码</label>
          <input v-model="password" type="password" />
          <p><button type="button" class="ghost" @click="forgot = true">忘记密码</button></p>
        </template>
        <template v-else-if="mode === 'sms'">
          <label>手机号</label>
          <input v-model="phone" />
          <label>短信验证码</label>
          <div class="row"><input v-model="code" /><button type="button" class="ghost" @click="sendSms">获取验证码</button></div>
        </template>
        <template v-else>
          <button type="button" class="ghost" @click="startQr">刷新二维码</button>
          <p v-if="ticket">本地扫码票据：{{ ticket }}</p>
          <button v-if="ticket" type="button" class="ghost" @click="confirmQr">本地确认扫码</button>
          <p class="muted">当前微信登录为本地模拟，未连接微信开放平台。</p>
        </template>
        <p v-if="hint" class="muted">{{ hint }}</p>
        <p v-if="error" class="error">{{ error }}</p>
        <button class="primary" style="width:100%;margin-top:12px" :disabled="busy">登录</button>
        <p class="muted"><button type="button" class="ghost" @click="platform = !platform">{{ platform ? '返回租户登录' : '平台管理员登录' }}</button></p>
      </form>
    </section>
    <div v-if="forgot" class="mask" @click="forgot = false"></div>
    <div v-if="forgot" class="modal">
      <h3>通过手机号重置密码</h3>
      <label>租户标识</label><input v-model="tenant" />
      <label>手机号</label><input v-model="phone" />
      <button class="ghost" type="button" @click="sendReset">获取验证码</button>
      <label>验证码</label><input v-model="code" />
      <label>新密码</label><input v-model="password" type="password" />
      <p v-if="hint" class="muted">{{ hint }}</p>
      <p v-if="error" class="error">{{ error }}</p>
      <button class="primary" type="button" @click="resetPassword">重置</button>
    </div>
  </div>
</template>

<script setup>
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { api, setSession } from '../api'

const router = useRouter()
const mode = ref('password')
const platform = ref(false)
const tenant = ref('demo')
const loginName = ref('')
const password = ref('')
const phone = ref('')
const code = ref('')
const ticket = ref('')
const hint = ref('')
const error = ref('')
const busy = ref(false)
const forgot = ref(false)

async function submit() {
  error.value = ''
  busy.value = true
  try {
    if (platform.value) {
      const body = await api('/api/v1/platform/auth/login', { method: 'POST', body: JSON.stringify({ login_name: loginName.value, password: password.value }) })
      setSession({ token: body.data.token, admin: body.data.admin })
      router.push('/platform')
      return
    }
    let body
    if (mode.value === 'sms') {
      body = await api('/api/v1/auth/sms/login', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value, phone: phone.value, code: code.value }) })
    } else if (mode.value === 'wechat') {
      body = await api('/api/v1/auth/wechat/qrcode/' + ticket.value)
      if (!body.data.token) throw new Error('尚未确认扫码')
    } else {
      body = await api('/api/v1/auth/login', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value, login_name: loginName.value, password: password.value }) })
    }
    setSession(body.data)
    const menus = body.data.user?.menus || []
    router.push(menus.includes('todos') ? '/todos' : menus.includes('statistics') ? '/statistics' : '/todos')
  } catch (e) {
    error.value = e.message
  } finally {
    busy.value = false
  }
}

async function sendSms() {
  error.value = ''
  hint.value = ''
  try {
    const body = await api('/api/v1/auth/sms/send', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value, phone: phone.value, purpose: 'login' }) })
    hint.value = body.data.message + (body.data.local_code ? ' 本地验证码：' + body.data.local_code : '')
  } catch (e) { error.value = e.message }
}
async function sendReset() {
  error.value = ''
  hint.value = ''
  try {
    const body = await api('/api/v1/auth/sms/send', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value, phone: phone.value, purpose: 'reset' }) })
    hint.value = body.data.message + (body.data.local_code ? ' 本地验证码：' + body.data.local_code : '')
  } catch (e) { error.value = e.message }
}
async function resetPassword() {
  try {
    await api('/api/v1/auth/password/reset-by-sms', { method: 'POST', body: JSON.stringify({
      tenant_code: tenant.value, phone: phone.value, code: code.value, new_password: password.value, confirm_password: password.value
    }) })
    hint.value = '密码已重置，请重新登录'
    forgot.value = false
  } catch (e) { error.value = e.message }
}
async function startQr() {
  const body = await api('/api/v1/auth/wechat/qrcode', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value }) })
  ticket.value = body.data.ticket
  hint.value = body.data.message
}
async function confirmQr() {
  await api('/api/v1/auth/wechat/qrcode/' + ticket.value + '/local-confirm', { method: 'POST', body: JSON.stringify({ openid: 'wx-admin-' + tenant.value }) })
  hint.value = '本地已确认，请点击登录'
}
</script>
