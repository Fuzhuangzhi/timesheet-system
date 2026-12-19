<template>
  <div class="layout">
    <aside :class="{ open: navOpen }" @click="navOpen = false">
      <div class="brand">工时管理</div>
      <template v-for="group in nav" :key="group.group">
        <div class="group">{{ group.group }}</div>
        <router-link v-for="item in group.items" :key="item.path" :to="item.path">{{ item.label }}</router-link>
      </template>
    </aside>
    <section>
      <header class="topbar">
        <div class="row">
          <button class="ghost menu-btn" @click="navOpen = !navOpen">菜单</button>
          <strong>{{ title }}</strong>
        </div>
        <div class="row">
          <button class="ghost" @click="openMessages">消息 {{ unread }}</button>
          <span class="muted">{{ roleText }}</span>
          <div class="menu">
            <button class="ghost" @click="menu = !menu">{{ user.nickname || user.name || user.login_name }}</button>
            <div v-if="menu" class="menu-pop">
              <button @click="passwordOpen = true; menu = false">修改密码</button>
              <button @click="logout">退出登录</button>
            </div>
          </div>
        </div>
      </header>
      <div class="content">
        <router-view />
      </div>
    </section>

    <div v-if="passwordOpen || forcePassword" class="mask"></div>
    <div v-if="passwordOpen || forcePassword" class="modal">
      <h3>修改密码</h3>
      <p v-if="forcePassword" class="muted">首次登录需要修改初始密码。</p>
      <label>当前密码</label><input v-model="pwd.old" type="password" />
      <label>新密码</label><input v-model="pwd.next" type="password" />
      <label>确认新密码</label><input v-model="pwd.confirm" type="password" />
      <p v-if="pwdError" class="error">{{ pwdError }}</p>
      <div class="row">
        <button class="primary" @click="changePassword">保存</button>
        <button v-if="!forcePassword" class="ghost" @click="passwordOpen = false">取消</button>
      </div>
    </div>

    <div v-if="messagesOpen" class="mask" @click="messagesOpen = false"></div>
    <div v-if="messagesOpen" class="drawer">
      <h3>站内消息</h3>
      <div v-for="item in messages" :key="item.id" class="flow-node">
        <strong>{{ item.title }}</strong>
        <p>{{ item.content }}</p>
        <button class="ghost" @click="read(item.id)">标为已读</button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api, clearSession } from '../api'
import { currentUser, visibleNav } from '../session'

const route = useRoute()
const router = useRouter()
const user = ref(currentUser())
const nav = computed(() => visibleNav(user.value))
const menu = ref(false)
const navOpen = ref(false)
const passwordOpen = ref(false)
const forcePassword = ref(Boolean(user.value.must_change_password))
const messagesOpen = ref(false)
const messages = ref([])
const unread = ref(0)
const pwd = reactive({ old: '', next: '', confirm: '' })
const pwdError = ref('')
const title = computed(() => route.meta.title || documentTitle(route.path))
const roleText = computed(() => (user.value.roles || []).map(r => r.name).join('、'))

function documentTitle(path) {
  const hit = nav.value.flatMap(g => g.items).find(item => path.startsWith(item.path))
  return hit ? hit.label : '工时管理'
}

async function refreshUser() {
  const body = await api('/api/v1/auth/me')
  user.value = body.data
  localStorage.setItem('user', JSON.stringify(body.data))
  forcePassword.value = Boolean(body.data.must_change_password)
}

async function openMessages() {
  messagesOpen.value = true
  const body = await api('/api/v1/notifications')
  messages.value = body.data || []
  unread.value = messages.value.filter(item => !item.read_at).length
}

async function read(id) {
  await api('/api/v1/notifications/' + id + '/read', { method: 'POST' })
  await openMessages()
}

async function changePassword() {
  pwdError.value = ''
  try {
    await api('/api/v1/me/password', { method: 'POST', body: JSON.stringify({
      old_password: pwd.old, new_password: pwd.next, confirm_password: pwd.confirm
    }) })
    clearSession()
    router.push('/login')
  } catch (e) { pwdError.value = e.message }
}

async function logout() {
  try { await api('/api/v1/auth/logout', { method: 'POST' }) } catch {}
  clearSession()
  router.push('/login')
}

onMounted(async () => {
  try {
    await refreshUser()
    const body = await api('/api/v1/notifications')
    unread.value = (body.data || []).filter(item => !item.read_at).length
  } catch {}
})
</script>
