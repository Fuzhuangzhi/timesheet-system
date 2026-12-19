<template>
  <view class="page">
    <text class="title">企业技术人员工时管理</text>
    <text class="muted">APP 与企业微信小程序先填写租户标识</text>
    <input v-model="tenant" placeholder="租户标识" />
    <view class="tabs">
      <text :class="{ active: mode === 'password' }" @click="mode = 'password'">用户名密码</text>
      <text :class="{ active: mode === 'sms' }" @click="mode = 'sms'">手机号</text>
    </view>
    <view v-if="mode === 'password'">
      <input v-model="loginName" placeholder="登录账号" />
      <input v-model="password" password placeholder="密码" />
    </view>
    <view v-else>
      <input v-model="phone" placeholder="手机号" />
      <button @click="sendSms">获取验证码</button>
      <input v-model="code" placeholder="验证码" />
    </view>
    <button type="primary" @click="login">登录</button>
    <button @click="wechatLogin">微信登录</button>
    <button @click="wecomLogin">企业微信一键登录</button>
    <text class="muted">微信和企业微信当前为本地模拟，未连接真实开放平台。未绑定的账号不能登录。</text>
    <text class="muted">{{ hint }}</text>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request, clientName } from '../../common/api.js'
export default {
  data() {
    return { mode: 'password', tenant: 'demo', loginName: '', password: '', phone: '', code: '', hint: '', error: '' }
  },
  methods: {
    save(body) {
      uni.setStorageSync('token', body.data.token)
      uni.setStorageSync('user', body.data.user || {})
      uni.switchTab({ url: '/pages/index/index' })
    },
    async login() {
      this.error = ''
      try {
        const path = this.mode === 'sms' ? '/api/v1/auth/sms/login' : '/api/v1/auth/login'
        const payload = this.mode === 'sms'
          ? { tenant_code: this.tenant, phone: this.phone, code: this.code }
          : { tenant_code: this.tenant, login_name: this.loginName, password: this.password }
        this.save(await request(path, 'POST', payload, clientName()))
      } catch (e) { this.error = e.message }
    },
    async sendSms() {
      this.error = ''
      try {
        const body = await request('/api/v1/auth/sms/send', 'POST', { tenant_code: this.tenant, phone: this.phone, purpose: 'login' })
        this.hint = body.data.message + (body.data.local_code ? ' 本地验证码 ' + body.data.local_code : '')
      } catch (e) { this.error = e.message }
    },
    async wechatLogin() {
      this.error = ''
      try {
        const qr = await request('/api/v1/auth/wechat/qrcode', 'POST', { tenant_code: this.tenant })
        await request('/api/v1/auth/wechat/qrcode/' + qr.data.ticket + '/local-confirm', 'POST', { openid: 'wx-admin-' + this.tenant })
        this.save(await request('/api/v1/auth/wechat/qrcode/' + qr.data.ticket, 'GET', {}, clientName()))
      } catch (e) { this.error = e.message }
    },
    async wecomLogin() {
      this.error = ''
      try {
        this.save(await request('/api/v1/auth/wecom-login', 'POST', { tenant_code: this.tenant, wecom_userid: 'wecom-admin' }, 'miniapp'))
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.title { font-size: 20px; font-weight: 700; }
.tabs { display: flex; gap: 16px; }
.active { color: #2f80ed; }
.muted { color: #667085; }
.error { color: #b42318; }
</style>
