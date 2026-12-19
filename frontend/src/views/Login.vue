<template>
  <div class="login-page">
    <section class="login-brand">
      <div class="brand-top"><span class="logo">时</span><span>企业技术人员工时管理系统</span></div>
      <div>
        <h1>工时申报有流程，<br />每一条都可追溯。</h1>
        <p>PC、APP（iOS 和安卓）、企业微信小程序三端数据一致，按权限查看记录。</p>
        <ul>
          <li>在线申报工时并上传附件</li>
          <li>项目负责人、部门负责人逐级审批</li>
          <li>审批结果通过多种渠道通知</li>
        </ul>
      </div>
      <small>内部系统 · 账号由系统管理员分配 · 每次登录、登出都会写入操作记录</small>
    </section>
    <section class="login-panel">
      <form class="login-card" @submit.prevent="submit">
        <h2>登录</h2>
        <div class="login-tabs" v-if="!platform">
          <button type="button" :class="{ on: mode === 'password' }" @click="switchMode('password')">用户名密码</button>
          <button type="button" :class="{ on: mode === 'wechat' }" @click="switchMode('wechat')">微信扫码</button>
          <button type="button" :class="{ on: mode === 'sms' }" @click="switchMode('sms')">手机号</button>
        </div>
        <p v-else class="muted">平台管理员登录</p>

        <div class="field" v-if="!platform">
          <label>租户标识</label>
          <input v-model="tenant" placeholder="请输入租户标识" autocomplete="organization" />
        </div>

        <template v-if="mode === 'password' || platform">
          <div class="field"><label>用户名</label><input v-model="loginName" placeholder="请输入用户名" autocomplete="username" /></div>
          <div class="field"><label>密码</label><input v-model="password" type="password" placeholder="请输入密码" autocomplete="current-password" /></div>
          <div class="row between" v-if="!platform">
            <label class="muted"><input type="checkbox" v-model="remember" /> 记住我</label>
            <a href="#" @click.prevent="switchMode('forgot')">忘记密码</a>
          </div>
          <button class="primary block" type="submit">登录</button>
          <p class="muted small" v-if="!platform">先填写租户标识，再登录。登录账号只在同一租户内不能重复。首次登录需修改初始密码。</p>
        </template>

        <template v-else-if="mode === 'wechat'">
          <div class="qr-box">
            <img v-if="qrImage" :src="qrImage" alt="微信登录二维码" />
            <div v-else class="qr-empty muted">填写租户标识后获取二维码</div>
          </div>
          <button type="button" class="block" @click="startQr">{{ qrImage ? '刷新二维码' : '获取二维码' }}</button>
          <p class="muted small">先填写租户标识，再使用微信扫一扫登录。二维码 5 分钟内有效，过期后可刷新。{{ qrStatus }}</p>
        </template>

        <template v-else-if="mode === 'sms'">
          <div class="field"><label>手机号</label><input v-model="phone" placeholder="请输入已绑定的手机号" /></div>
          <div class="field"><label>短信验证码</label>
            <div class="row"><input v-model="code" placeholder="验证码" /><button type="button" @click="sendSms('login')">{{ countdown > 0 ? countdown + ' 秒后重发' : '获取验证码' }}</button></div>
          </div>
          <button class="primary block" type="submit">登录</button>
          <p class="muted small">先填写租户标识。手机号需已由该租户管理员登记。</p>
        </template>

        <template v-else>
          <h3>忘记密码</h3>
          <div class="field"><label>已绑定手机号</label><input v-model="phone" /></div>
          <div class="field"><label>短信验证码</label>
            <div class="row"><input v-model="code" /><button type="button" @click="sendSms('reset')">获取验证码</button></div>
          </div>
          <div class="field"><label>新密码</label><input v-model="newPassword" type="password" /></div>
          <div class="field"><label>确认新密码</label><input v-model="confirmPassword" type="password" /></div>
          <button class="primary block" type="submit">重置密码</button>
          <a href="#" @click.prevent="switchMode('password')">返回登录</a>
        </template>

        <p v-if="hint" class="muted small">{{ hint }}</p>
        <p v-if="error" class="error">{{ error }}</p>
        <p class="platform-link"><a href="#" @click.prevent="platform = !platform; error = ''">{{ platform ? '返回租户登录' : '平台管理员登录' }}</a></p>
      </form>
    </section>
  </div>
</template>

<script setup>
import { onBeforeUnmount, ref } from 'vue'
import { useRouter } from 'vue-router'
import QRCode from 'qrcode'
import { api, setSession } from '../api'

const router = useRouter()
const mode = ref('password')
const platform = ref(false)
const tenant = ref('')
const loginName = ref('')
const password = ref('')
const remember = ref(false)
const phone = ref('')
const code = ref('')
const newPassword = ref('')
const confirmPassword = ref('')
const hint = ref('')
const error = ref('')
const ticket = ref('')
const qrImage = ref('')
const qrStatus = ref('')
const countdown = ref(0)
let pollTimer = null
let countTimer = null

function switchMode(next) {
  mode.value = next
  error.value = ''
  hint.value = ''
  stopPoll()
}
function needTenant() {
  if (!tenant.value.trim()) { error.value = '请填写租户标识'; return false }
  return true
}
function stopPoll() { if (pollTimer) { clearInterval(pollTimer); pollTimer = null } }

async function submit() {
  error.value = ''
  try {
    if (platform.value) {
      if (!loginName.value || !password.value) throw new Error('请输入用户名和密码')
      const body = await api('/api/v1/platform/auth/login', { method: 'POST', body: JSON.stringify({ login_name: loginName.value, password: password.value }) })
      setSession({ token: body.data.token, admin: body.data.admin }, remember.value)
    } else if (!needTenant()) {
      return
    } else if (mode.value === 'sms') {
      if (!phone.value || !code.value) throw new Error('请输入手机号和验证码')
      const body = await api('/api/v1/auth/sms/login', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value.trim(), phone: phone.value, code: code.value }) })
      setSession(body.data, remember.value)
    } else if (mode.value === 'forgot') {
      if (newPassword.value !== confirmPassword.value) throw new Error('两次输入的新密码不一致')
      const body = await api('/api/v1/auth/password/reset-by-sms', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value.trim(), phone: phone.value, code: code.value, new_password: newPassword.value, confirm_password: confirmPassword.value }) })
      hint.value = body.data.message
      mode.value = 'password'
      return
    } else if (mode.value === 'wechat') {
      return
    } else {
      if (!loginName.value || !password.value) throw new Error('请输入用户名和密码')
      const body = await api('/api/v1/auth/login', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value.trim(), login_name: loginName.value, password: password.value }) })
      setSession(body.data, remember.value)
    }
    stopPoll()
    router.push('/')
  } catch (e) {
    error.value = e.message
  }
}

async function sendSms(purpose) {
  error.value = ''
  if (!needTenant() || countdown.value > 0) return
  if (!/^1\d{10}$/.test(phone.value)) { error.value = '请输入正确的手机号'; return }
  try {
    const body = await api('/api/v1/auth/sms/send', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value.trim(), phone: phone.value, purpose }) })
    hint.value = '验证码已发送，请查收短信。'
    countdown.value = 60
    countTimer = setInterval(() => { countdown.value--; if (countdown.value <= 0) clearInterval(countTimer) }, 1000)
  } catch (e) { error.value = e.message }
}

async function startQr() {
  error.value = ''
  if (!needTenant()) return
  stopPoll()
  try {
    const body = await api('/api/v1/auth/wechat/qrcode', { method: 'POST', body: JSON.stringify({ tenant_code: tenant.value.trim() }) })
    ticket.value = body.data.ticket
    qrImage.value = await QRCode.toDataURL('timesheet-wechat-login:' + ticket.value, { width: 180, margin: 1 })
    qrStatus.value = body.data.driver === 'local' ? '微信扫码登录尚未接入微信开放平台，暂时无法通过扫码完成登录。' : '请使用微信扫码'
    const deadline = Date.now() + (body.data.expires_in || 300) * 1000
    pollTimer = setInterval(async () => {
      if (Date.now() > deadline) { stopPoll(); qrStatus.value = '二维码已过期，请刷新。'; return }
      try {
        const res = await api('/api/v1/auth/wechat/qrcode/' + ticket.value)
        if (res.data.token) { stopPoll(); setSession(res.data, remember.value); router.push('/') }
        else if (res.data.status === 'expired') { stopPoll(); qrStatus.value = '二维码已过期，请刷新。' }
      } catch (e) { stopPoll(); error.value = e.message }
    }, 2000)
  } catch (e) { error.value = e.message }
}
onBeforeUnmount(() => { stopPoll(); if (countTimer) clearInterval(countTimer) })
</script>

<style scoped>
.login-page { min-height: 100vh; display: grid; grid-template-columns: 36% 1fr; background: #f5f7fb; }
.login-brand { background: #0f2742; color: #fff; padding: 40px 48px; display: flex; flex-direction: column; justify-content: space-between; }
.brand-top { display: flex; align-items: center; gap: 10px; font-weight: 600; }
.logo { background: #2f80ed; border-radius: 8px; width: 32px; height: 32px; display: grid; place-items: center; }
.login-brand h1 { font-size: 30px; line-height: 1.4; }
.login-brand li { margin: 8px 0; }
.login-brand small { color: #94a3b8; }
.login-panel { display: grid; place-items: center; padding: 32px; }
.login-card { width: 380px; background: #fff; border-radius: 12px; padding: 28px; box-shadow: 0 8px 30px rgba(15,39,66,.08); display: flex; flex-direction: column; gap: 6px; }
.login-tabs { display: flex; gap: 24px; border-bottom: 1px solid #e2e8f0; margin-bottom: 8px; }
.login-tabs button { border: 0; background: none; padding: 8px 0; color: #64748b; border-radius: 0; }
.login-tabs button.on { color: #2f80ed; border-bottom: 2px solid #2f80ed; }
.login-card input:not([type=checkbox]) { width: 100%; box-sizing: border-box; padding: 9px 10px; border: 1px solid #cbd5e1; border-radius: 6px; }
.block { width: 100%; margin-top: 8px; padding: 10px; }
.primary { background: #2f80ed; color: #fff; }
.between { justify-content: space-between; }
.small { font-size: 12px; }
.qr-box { display: grid; place-items: center; min-height: 190px; }
.platform-link { text-align: right; font-size: 12px; }
a { color: #2f80ed; text-decoration: none; }
@media (max-width: 860px) { .login-page { grid-template-columns: 1fr; } .login-brand { display: none; } }
</style>
