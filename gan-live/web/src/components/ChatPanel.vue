<script setup>
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { Client } from '@stomp/stompjs'
import { Send } from '@lucide/vue'
import { api } from '../api/client.js'
import { useAuth } from '../stores/auth.js'

const props = defineProps({
  slug: { type: String, required: true },
})

const auth = useAuth()
const messages = ref([])
const input = ref('')
const loading = ref(true)
const loadError = ref('')
const sendError = ref('')
const sending = ref(false)
const wsState = ref('connecting') // connecting / online / offline
const listEl = ref(null)
const inputEl = ref(null)
const now = ref(Date.now())

let client = null
let disposed = false
let clock = null

const HISTORY_WINDOW_MS = 3 * 24 * 60 * 60 * 1000

// 即使有旧数据被带到页面上（例如跨过零点、或断线重连），也只展示最近三天的评论
const visibleMessages = computed(() => messages.value.filter((message) => {
  const timestamp = new Date(message?.createdAt).getTime()
  return Number.isFinite(timestamp) && now.value - timestamp <= HISTORY_WINDOW_MS
}))

const wsLabel = computed(() => {
  if (wsState.value === 'online') return '实时连接'
  if (wsState.value === 'offline') return '重连中…'
  return '连接中…'
})

function fmtTime(value) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const time = date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' })
  const today = new Date(now.value)
  const isToday = date.getFullYear() === today.getFullYear()
    && date.getMonth() === today.getMonth()
    && date.getDate() === today.getDate()
  if (isToday) return time
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${month}-${day} ${time}`
}

function scrollToBottom(force = false) {
  nextTick(() => {
    const el = listEl.value
    if (!el) return
    const nearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 120
    if (force || nearBottom) el.scrollTop = el.scrollHeight
  })
}

function addMessage(message, force = false) {
  if (!message || message.messageId == null) return
  if (messages.value.some((item) => item.messageId === message.messageId)) return // 广播 + REST 响应可能重复
  messages.value.push(message)
  scrollToBottom(force)
}

async function loadHistory() {
  loading.value = true
  loadError.value = ''
  try {
    const data = await api(`/rooms/${encodeURIComponent(props.slug)}/messages?limit=50`)
    messages.value = Array.isArray(data) ? data : []
  } catch (error) {
    loadError.value = error?.message || '历史评论加载失败'
  } finally {
    loading.value = false
  }
  // 等评论列表真正从「加载中」切换成消息节点后再滚到底部，
  // 否则 scrollTop 会在加载态里被重置为 0，只能看到本次加载的第一条。
  await nextTick()
  scrollToBottom(true)
}

function connectSocket() {
  const proto = window.location.protocol === 'https:' ? 'wss' : 'ws'
  client = new Client({
    brokerURL: `${proto}://${window.location.host}/ganlive/ws`,
    reconnectDelay: 2500,
    heartbeatIncoming: 10000,
    heartbeatOutgoing: 10000,
    onConnect: () => {
      if (disposed) return
      wsState.value = 'online'
      // 重连后会重新订阅；addMessage 按 id 去重
      client.subscribe(`/topic/rooms/${props.slug}`, (frame) => {
        try {
          addMessage(JSON.parse(frame.body))
        } catch {
          // 广播格式异常就忽略，不影响聊天输入
        }
      })
    },
    onWebSocketClose: () => {
      if (!disposed) wsState.value = 'offline'
    },
    onStompError: () => {
      if (!disposed) wsState.value = 'offline'
    },
    onWebSocketError: () => {
      if (!disposed) wsState.value = 'offline'
    },
  })
  client.activate()
}

async function send() {
  const content = input.value.trim()
  if (!content || sending.value) return

  sending.value = true
  sendError.value = ''
  // 发送期间不禁用输入框：先清空已发出的内容并保持焦点，用户可以马上接着输入下一条。
  input.value = ''
  await nextTick()
  inputEl.value?.focus()
  try {
    const saved = await api(`/rooms/${encodeURIComponent(props.slug)}/messages`, {
      method: 'POST',
      body: { content },
    })
    addMessage(saved, true)
    // 如果 WS 恰好在线，稍后会收到同 id 的广播，addMessage 会去重
  } catch (error) {
    sendError.value = error?.message || '发送失败'
    // 发送失败且用户还没输入新内容时，把原文放回输入框方便重发
    if (!input.value) input.value = content
  } finally {
    sending.value = false
    await nextTick()
    inputEl.value?.focus()
  }
}

onMounted(async () => {
  clock = window.setInterval(() => { now.value = Date.now() }, 60_000)
  await loadHistory()
  connectSocket()
})

onBeforeUnmount(() => {
  disposed = true
  window.clearInterval(clock)
  try {
    client?.deactivate()
  } catch {
    // 忽略
  }
})
</script>

<template>
  <section class="chat card">
    <header class="chat-head">
      <div>
        <h2>直播间评论</h2>
        <span class="ws-state" :class="wsState"><i></i>{{ wsLabel }}</span>
      </div>
    </header>

    <div ref="listEl" class="chat-list">
      <div v-if="loading" class="state-box">
        <span class="spinner"></span>
        <span>加载评论…</span>
      </div>
      <p v-else-if="loadError" class="error-text">{{ loadError }}</p>
      <template v-else>
        <p v-if="!visibleMessages.length" class="chat-empty">还没有人说话，来抢个沙发吧。</p>
        <article
          v-for="message in visibleMessages"
          :key="message.messageId"
          class="msg"
          :class="{ mine: message.username === auth.user?.username }"
        >
          <div class="msg-head">
            <span class="msg-nick">{{ message.username }}</span>
            <time>{{ fmtTime(message.createdAt) }}</time>
          </div>
          <p class="msg-text">{{ message.content }}</p>
        </article>
      </template>
    </div>

    <form class="chat-form" @submit.prevent="send">
      <input
        ref="inputEl"
        v-model="input"
        class="input"
        type="text"
        maxlength="500"
        autocomplete="off"
        placeholder="说点什么…（最多 500 字）"
      />
      <button class="btn btn-primary btn-sm" type="submit" :disabled="sending || !input.trim()">
        <Send :size="15" />
        {{ sending ? '发送中' : '发送' }}
      </button>
    </form>
    <p v-if="sendError" class="error-text chat-error">{{ sendError }}</p>
  </section>
</template>

<style scoped>
.chat { display: flex; flex-direction: column; min-height: 420px; max-height: 640px; overflow: hidden; }
.chat-head { padding: 16px 18px 13px; border-bottom: 1px solid var(--line); }
.chat-head h2 { margin: 0 0 6px; font-size: 15px; font-weight: 600; letter-spacing: 0.02em; }
.ws-state { display: inline-flex; align-items: center; gap: 6px; font-size: 11.5px; color: var(--muted); }
.ws-state i { width: 6px; height: 6px; border-radius: 50%; background: #a1a1aa; }
.ws-state.online { color: var(--accent); }
.ws-state.online i { background: var(--accent); box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.14); }
.ws-state.offline { color: var(--warn); }
.ws-state.offline i { background: var(--warn); }

.chat-list {
  flex: 1; min-height: 0; overflow-y: auto; padding: 14px 16px;
  display: flex; flex-direction: column; gap: 12px;
  scrollbar-width: thin; scrollbar-color: rgba(0, 0, 0, 0.18) transparent;
}
.chat-empty { margin: auto; color: var(--muted); font-size: 13px; text-align: center; }
.msg { padding: 8px 11px; border-radius: 12px; background: rgba(0, 0, 0, 0.025); border: 1px solid transparent; }
.msg.mine { background: rgba(37, 99, 235, 0.06); border-color: rgba(37, 99, 235, 0.12); }
.msg-head { display: flex; align-items: baseline; justify-content: space-between; gap: 8px; margin-bottom: 3px; }
.msg-nick { min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 12px; font-weight: 600; color: var(--accent); }
.msg.mine .msg-nick { color: #1d4ed8; }
.msg-head time { flex-shrink: 0; white-space: nowrap; font-size: 10.5px; color: #a1a1aa; }
.msg-text { margin: 0; font-size: 13.5px; line-height: 1.6; white-space: pre-wrap; overflow-wrap: anywhere; }

.chat-form { display: flex; gap: 8px; padding: 12px 14px; border-top: 1px solid var(--line); align-items: center; }
.chat-form .input { padding: 9px 12px; font-size: 13.5px; }
.chat-form .btn { min-height: 36px; }
.chat-error { margin: 0; padding: 0 16px 10px; }
</style>
