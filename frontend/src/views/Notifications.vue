<template>
  <section class="panel">
    <div class="tabs">
      <button :class="{ active: tab === 'channels' }" @click="tab = 'channels'">渠道与事件</button>
      <button :class="{ active: tab === 'deliveries' }" @click="tab = 'deliveries'">发送记录</button>
      <button :class="{ active: tab === 'mine' }" @click="tab = 'mine'">我的通知偏好</button>
    </div>
    <div v-if="tab === 'channels'">
      <table>
        <thead><tr><th>渠道</th><th>状态</th><th>实现</th><th>说明</th><th></th></tr></thead>
        <tbody>
          <tr v-for="row in channels" :key="row.id">
            <td>{{ channelText(row.channel) }}</td>
            <td>{{ row.enabled ? '开启' : '关闭' }}</td>
            <td>{{ row.driver === 'local' ? '本地模拟' : row.driver }}</td>
            <td>{{ row.note }}</td>
            <td><button class="ghost" @click="toggle(row)">{{ row.enabled ? '关闭' : '开启' }}</button></td>
          </tr>
        </tbody>
      </table>
      <p class="muted">邮件、企业微信、飞书、钉钉和群机器人当前为本地模拟，未连接真实通道。配置客户密钥前不会假装发送成功。</p>
      <h3>事件</h3>
      <p>待审批、审批通过、审批驳回、审批超时、审批被转交、每日未申报提醒、接口错误或系统资源告警。接收人按审批和权限规则确定。</p>
    </div>
    <div v-else-if="tab === 'deliveries'">
      <div class="stats">
        <div class="stat"><div>今日发送</div><strong>{{ summary.today_sent || 0 }}</strong></div>
        <div class="stat"><div>成功</div><strong>{{ summary.today_success || 0 }}</strong></div>
        <div class="stat"><div>失败</div><strong>{{ summary.today_failed || 0 }}</strong></div>
        <div class="stat"><div>已开启渠道</div><strong>{{ summary.enabled_channels || 0 }}</strong></div>
      </div>
      <div class="filters">
        <input v-model="eventName" placeholder="事件" />
        <select v-model="channel"><option value="">全部渠道</option><option value="in_app">站内消息</option><option value="email">邮件</option><option value="wecom">企业微信</option><option value="feishu">飞书</option><option value="dingtalk">钉钉</option><option value="robot">群机器人</option></select>
        <select v-model="result"><option value="">全部结果</option><option value="simulated">本地模拟</option><option value="success">成功</option><option value="failed">失败</option></select>
        <input v-model="receiver" placeholder="接收人" />
      </div>
      <ListToolbar list="notification-deliveries" :selected="selected" :rows="visibleDeliveries" label-key="channel" :fields="['status']" @done="load" />
      <button class="ghost" :disabled="!selected.length" @click="retrySelected">重试所选失败记录</button>
      <table>
        <thead><tr><th></th><th>时间</th><th>事件</th><th>接收人</th><th>渠道</th><th>关联申报</th><th>结果</th><th>失败原因</th><th>重试次数</th><th></th></tr></thead>
        <tbody>
          <tr v-for="row in visibleDeliveries" :key="row.id">
            <td><input type="checkbox" :value="row.id" v-model="selected" /></td>
            <td>{{ formatTime(row.sent_at || row.created_at) }}</td>
            <td>{{ row.event || row.title }}</td>
            <td>{{ row.user_name }} {{ row.user_login }}</td>
            <td>{{ channelText(row.channel) }}</td>
            <td>{{ row.timesheet_id || '' }}</td>
            <td>{{ row.status }}</td>
            <td>{{ row.error_message }}</td>
            <td>{{ row.retry_count || 0 }}</td>
            <td><button v-if="row.status === 'failed'" class="ghost" @click="retry(row.id)">手动重试</button></td>
          </tr>
        </tbody>
      </table>
    </div>
    <div v-else>
      <label v-for="row in prefs" :key="row.channel">
        <input type="checkbox" :checked="row.enabled" :disabled="row.locked" @change="row.enabled = $event.target.checked" />
        {{ channelText(row.channel) }} <span v-if="row.locked" class="muted">不可选</span>
      </label>
      <button class="primary" @click="savePrefs">保存偏好</button>
    </div>
    <p v-if="error" class="error">{{ error }}</p>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { api } from '../api'
import ListToolbar from '../components/ListToolbar.vue'
import { includesText } from '../list'
import { formatTime } from '../session'

const tab = ref('channels')
const channels = ref([])
const deliveries = ref([])
const prefs = ref([])
const selected = ref([])
const summary = ref({})
const eventName = ref('')
const channel = ref('')
const result = ref('')
const receiver = ref('')
const error = ref('')
const visibleDeliveries = computed(() => deliveries.value.filter(row => {
  if (channel.value && row.channel !== channel.value) return false
  if (result.value && row.status !== result.value) return false
  return includesText(row.event || row.title, eventName.value) && includesText((row.user_name || '') + (row.user_login || ''), receiver.value)
}))
function channelText(value) {
  return ({ in_app: '站内消息', email: '邮件', wecom: '企业微信', feishu: '飞书', dingtalk: '钉钉', robot: '群机器人' })[value] || value
}
async function load() {
  error.value = ''
  try {
    channels.value = (await api('/api/v1/notification-channels')).data || []
    deliveries.value = (await api('/api/v1/notification-deliveries')).data || []
    summary.value = (await api('/api/v1/notification-deliveries/summary')).data || {}
    prefs.value = (await api('/api/v1/me/notification-preferences')).data || []
  } catch (e) { error.value = e.message }
}
async function toggle(row) {
  try { await api('/api/v1/notification-channels/' + row.id, { method: 'PUT', body: JSON.stringify({ enabled: !row.enabled }) }); await load() } catch (e) { error.value = e.message }
}
async function retry(id) {
  try { await api('/api/v1/notification-deliveries/' + id + '/retry', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function retrySelected() {
  try {
    await api('/api/v1/notification-deliveries/batch-retry', { method: 'POST', body: JSON.stringify({ ids: selected.value }) })
    await load()
  } catch (e) { error.value = e.message }
}
async function savePrefs() {
  try { prefs.value = (await api('/api/v1/me/notification-preferences', { method: 'PUT', body: JSON.stringify(prefs.value) })).data } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
