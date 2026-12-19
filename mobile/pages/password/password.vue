<template>
  <view class="page">
    <input v-model="oldPassword" password placeholder="当前密码" />
    <input v-model="newPassword" password placeholder="新密码" />
    <input v-model="confirm" password placeholder="确认新密码" />
    <text v-if="confirm && newPassword !== confirm" class="error">两次输入的新密码不一致</text>
    <button type="primary" @click="save">保存</button>
    <text class="error">{{ error }}</text>
  </view>
</template>

<script>
import { request } from '../../common/api.js'
export default {
  data() { return { oldPassword: '', newPassword: '', confirm: '', error: '' } },
  methods: {
    async save() {
      this.error = ''
      if (this.newPassword !== this.confirm) { this.error = '两次输入的新密码不一致'; return }
      try {
        await request('/api/v1/me/password', 'POST', {
          old_password: this.oldPassword, new_password: this.newPassword, confirm_password: this.confirm
        })
        uni.removeStorageSync('token')
        uni.reLaunch({ url: '/pages/login/login' })
      } catch (e) { this.error = e.message }
    }
  }
}
</script>

<style>
.page { padding: 24px; display: flex; flex-direction: column; gap: 12px; }
.error { color: #b42318; }
</style>
