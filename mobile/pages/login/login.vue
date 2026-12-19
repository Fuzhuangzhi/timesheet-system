<template>
  <view class="page">
    <text class="title">工时管理系统</text>
    <view class="tabs">
      <text :class="{ on: mode === 'password' }" @click="mode = 'password'">账号密码</text>
      <text :class="{ on: mode === 'sms' }" @click="mode = 'sms'">手机号</text>
      <text v-if="isWecom" :class="{ on: mode === 'wecom' }" @click="mode = 'wecom'">企业微信</text>
    </view>
    <input v-model="tenant" placeholder="租户标识（必填）" />
    <template v-if="mode === 'password'">
      <input v-model="loginName" placeholder="登录账号" />
      <input v-model="password" password placeholder="密码" />
      <view class="between">
        <label><checkbox :checked="remember" @click="remember = !remember" />记住登录状态</label>
        <text class="link" @click="mode = 'reset'">忘记密码</text>
      </view>
      <button type="primary" @click="login">登录</button>
      <view v-if="!isWecom" class="other">
        <text class="muted">其他登录方式</text>
        <view class="row">
          <button size="mini" @click="wechatLogin">微信登录</button>
          <button size="mini" @click="mode = 'sms'">手机号登录</button>
        </view>
      </view>
    </template>
    <template v-else-if="mode === 'sms'">
      <input v-model="phone" placeholder="手机号" />
      <button @click="sendSms('login')">获取验证码</button>
      <input v-model="code" placeholder="验证码" />
      <button type="primary" @click="smsLogin">登录</button>
    </template>
    <template v-else-if="mode === 'wecom'">
      <text class="muted">使用企业微信身份登录，需管理员先绑定企业微信账号。</text>
      <button type="primary" @click="wecomLogin">企业微信登录</button>
    </template>
    <template v-else>
      <input v-model="phone" placeholder="已绑定手机号" />
      <button @click="sendSms('reset')">获取验证码</button>
      <input v-model="code" placeholder="验证码" />
      <input v-model="newPassword" password placeholder="新密码" />
      <input v-model="confirm" password placeholder="确认新密码" />
      <button type="primary" @click="reset">重置密码</button>
      <text class="link" @click="mode = 'password'">返回登录</text>
    </template>
    <text>{{ hint }}</text>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request, saveToken } from '../../common/api.js'
export default {
  data() {
    let isWecom = false
    // #ifdef MP-WEIXIN
    isWecom = true
    // #endif
    return { isWecom, mode: isWecom ? 'wecom' : 'password', tenant: '', loginName: '', password: '', phone: '', code: '', newPassword: '', confirm: '', hint: '', error: '', remember: true }
  },
  methods: {
    client() { return this.isWecom ? 'wecom' : 'app' },
    checkTenant() {
      if (!this.tenant.trim()) { this.error = '请填写租户标识'; return false }
      return true
    },
    done(body) {
      saveToken(body.data.token, this.remember)
      uni.setStorageSync('client', this.client())
      uni.reLaunch({ url: '/pages/index/index' })
    },
    async login() {
      this.error = ''
      if (!this.checkTenant()) return
      if (!this.loginName || !this.password) { this.error = '请输入登录账号和密码'; return }
      try {
        this.done(await request('/api/v1/auth/login', 'POST', { tenant_code: this.tenant.trim(), login_name: this.loginName, password: this.password }, this.client()))
      } catch (e) { this.error = e.message }
    },
    async sendSms(purpose) {
      this.error = ''
      if (!this.checkTenant()) return
      try {
        const body = await request('/api/v1/auth/sms/send', 'POST', { tenant_code: this.tenant.trim(), phone: this.phone, purpose }, this.client())
        this.hint = '验证码已发送，请查收短信。'
      } catch (e) { this.error = e.message }
    },
    async smsLogin() {
      this.error = ''
      if (!this.checkTenant()) return
      try {
        this.done(await request('/api/v1/auth/sms/login', 'POST', { tenant_code: this.tenant.trim(), phone: this.phone, code: this.code }, this.client()))
      } catch (e) { this.error = e.message }
    },
    wechatLogin() {
      this.error = ''
      if (!this.checkTenant()) return
      this.error = '微信登录需要接入微信开放平台，当前版本尚未接入，请使用账号密码或手机号登录'
    },
    wecomLogin() {
      this.error = ''
      if (!this.checkTenant()) return
      uni.login({
        success: async (res) => {
          try {
            this.done(await request('/api/v1/auth/wecom-login', 'POST', { tenant_code: this.tenant.trim(), wecom_userid: res.code }, 'wecom'))
          } catch (e) { this.error = e.message }
        },
        fail: () => { this.error = '企业微信登录失败' }
      })
    },
    async reset() {
      this.error = ''
      if (!this.checkTenant()) return
      if (this.newPassword !== this.confirm) { this.error = '两次输入的新密码不一致'; return }
      try {
        const body = await request('/api/v1/auth/password/reset-by-sms', 'POST', { tenant_code: this.tenant.trim(), phone: this.phone, code: this.code, new_password: this.newPassword, confirm_password: this.confirm }, this.client())
        this.hint = body.data.message
        this.mode = 'password'
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.title { font-size: 20px; font-weight: bold; }
.tabs { display: flex; gap: 16px; }
.tabs .on { color: #1f6f8b; font-weight: bold; }
.link { color: #1f6f8b; }
.muted { color: #64748b; }
.error { color: #b42318; }
.between { display: flex; justify-content: space-between; }
.other { display: flex; flex-direction: column; align-items: center; gap: 8px; }
.row { display: flex; gap: 12px; }
</style>
