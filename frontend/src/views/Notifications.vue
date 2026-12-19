<template>
  <h2>通知设置</h2>
  <div class="tabs">
    <button :class="{ active: tab === 'channels' }" @click="tab = 'channels'">渠道</button>
    <button :class="{ active: tab === 'deliveries' }" @click="tab = 'deliveries'">发送记录</button>
    <button :class="{ active: tab === 'mine' }" @click="tab = 'mine'">我的消息</button>
  </div>
  <p v-if="error" class="error">{{ error }}</p>
  <DataTable v-if="tab === 'channels'" :rows="channels" :columns="channelColumns">
    <template #actions="{ row }"><button @click="toggle(row)">{{ row.enabled ? '停用' : '启用' }}</button></template>
  </DataTable>
  <DataTable v-else-if="tab === 'deliveries'" :rows="deliveries" :columns="deliveryColumns">
    <template #actions="{ row }"><button v-if="row.status === 'failed'" @click="retry(row)">重试</button></template>
  </DataTable>
  <DataTable v-else :rows="messages" :columns="messageColumns">
    <template #actions="{ row }"><button v-if="!row.read_at" @click="read(row)">标为已读</button></template>
  </DataTable>
</template>
<script setup>
import { onMounted, ref } from 'vue'
import { api } from '../api'
import DataTable from '../components/DataTable.vue'
import { AUDIT_COLUMNS } from '../components/table'
const tab = ref('channels'); const channels = ref([]); const deliveries = ref([]); const messages = ref([]); const error = ref('')
const CHANNEL = { in_app: '站内', email: '邮件', wecom: '企业微信', feishu: '飞书', dingtalk: '钉钉', robot: '机器人' }
const channelColumns = [
  { key: 'channel', label: '渠道', get: r => CHANNEL[r.channel] || r.channel },
  { key: 'enabled', label: '启用', get: r => r.enabled ? '是' : '否' },
  { key: 'driver', label: '驱动' }, { key: 'note', label: '说明' },
  ...AUDIT_COLUMNS
]
const deliveryColumns = [
  { key: 'channel', label: '渠道', get: r => CHANNEL[r.channel] || r.channel }, { key: 'status', label: '状态' },
  { key: 'error_message', label: '失败原因' }, { key: 'sent_at', label: '发送时间', time: true },
  ...AUDIT_COLUMNS
]
const messageColumns = [{ key: 'title', label: '标题' }, { key: 'content', label: '内容' }, { key: 'created_at', label: '时间', time: true }, { key: 'read_at', label: '已读时间', time: true }]
async function load() {
  error.value = ''
  try { channels.value = (await api('/api/v1/notification-channels')).data } catch (e) { error.value = e.message }
  try { deliveries.value = (await api('/api/v1/notification-deliveries')).data } catch {}
  try { messages.value = (await api('/api/v1/notifications')).data } catch {}
}
async function toggle(row) {
  try { await api('/api/v1/notification-channels/' + row.id, { method: 'PUT', body: JSON.stringify({ enabled: !row.enabled }) }); await load() } catch (e) { error.value = e.message }
}
async function retry(row) {
  try { await api('/api/v1/notification-deliveries/' + row.id + '/retry', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
async function read(row) {
  try { await api('/api/v1/notifications/' + row.id + '/read', { method: 'POST' }); await load() } catch (e) { error.value = e.message }
}
onMounted(load)
</script>
