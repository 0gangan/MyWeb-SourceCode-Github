<script setup>
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ArrowLeft, Settings } from '@lucide/vue'
import AppHeader from '../components/AppHeader.vue'
import LivePlayer from '../components/LivePlayer.vue'
import ChatPanel from '../components/ChatPanel.vue'
import { api } from '../api/client.js'

const route = useRoute()
const slug = computed(() => String(route.params.slug || ''))

const room = ref(null)
const loading = ref(true)
const error = ref('')

let pollTimer = null
let disposed = false

function stopPolling() {
  if (pollTimer) {
    clearInterval(pollTimer)
    pollTimer = null
  }
}

function startPolling() {
  if (!pollTimer) pollTimer = setInterval(load, 5000) // 每 5 秒看一次开播/下播状态
}

async function load() {
  const wanted = slug.value
  try {
    const data = await api(`/rooms/${encodeURIComponent(wanted)}`)
    if (disposed || wanted !== slug.value) return
    room.value = data
    error.value = ''
  } catch (e) {
    if (disposed || wanted !== slug.value) return
    if (e.status === 404) {
      room.value = null
      error.value = '这个直播间不存在，或者已经被删除了。'
      stopPolling()
    } else if (!room.value) {
      error.value = e?.message || '加载失败'
    }
  } finally {
    if (wanted === slug.value) loading.value = false
  }
}

onMounted(() => {
  load()
  startPolling()
})

onBeforeUnmount(() => {
  disposed = true
  stopPolling()
})

// 同一组件换 slug（/rooms/a → /rooms/b）时重新加载
watch(slug, () => {
  loading.value = true
  room.value = null
  error.value = ''
  load()
  startPolling()
})

const live = computed(() => room.value?.status === 'LIVE')
</script>

<template>
  <div class="page room-page">
    <AppHeader />

    <main class="page-main">
      <router-link class="back-link" to="/rooms"><ArrowLeft :size="15" /> 全部直播间</router-link>

      <div v-if="loading && !room" class="state-box card">
        <span class="spinner"></span>
        <span>加载直播间…</span>
      </div>

      <div v-else-if="!room" class="state-box card">
        <h2>找不到这个直播间</h2>
        <p class="muted">{{ error || '它可能已经被删除了。' }}</p>
        <router-link class="btn btn-sm" to="/rooms">回到直播间列表</router-link>
      </div>

      <template v-else>
        <header class="room-head">
          <div>
            <div class="room-meta">
              <span class="status-pill" :class="{ live }">
                <span class="dot"></span>{{ live ? '直播中' : '未开播' }}
              </span>
              <span class="meta-text">房主 {{ room.ownerUsername }}</span>
              <code class="meta-slug">/{{ room.slug }}</code>
            </div>
            <h1>{{ room.title }}</h1>
            <p v-if="room.description" class="room-desc">{{ room.description }}</p>
          </div>

          <router-link
            v-if="room.ownedByMe"
            class="btn btn-ghost"
            :to="{ name: 'room-settings', params: { slug: room.slug } }"
          >
            <Settings :size="16" /> 房间设置
          </router-link>
        </header>

        <div class="watch-layout">
          <div class="watch-main">
            <LivePlayer :key="`player-${room.slug}`" :slug="room.slug" :live="live" />
          </div>

          <aside class="watch-chat">
            <ChatPanel :key="room.slug" :slug="room.slug" />
          </aside>
        </div>
      </template>
    </main>
  </div>
</template>

<style scoped>
.room-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; margin-bottom: 22px; }
.room-meta { display: flex; align-items: center; flex-wrap: wrap; gap: 10px; margin-bottom: 12px; }
.meta-text { color: var(--muted); font-size: 12.5px; }
.meta-slug { color: #a1a1aa; font-size: 11.5px; }
.room-head h1 { margin: 0 0 8px; font-size: clamp(24px, 3.2vw, 30px); line-height: 1.25; font-weight: 650; letter-spacing: -0.01em; }
.room-desc { max-width: 760px; margin: 0; color: var(--muted); font-size: 14px; white-space: pre-wrap; }

/* 观看页比列表页更宽：播放区接近旧 LiveWeb 的大小（2560×1600 源在 762px 的框里会显得小/软） */
.room-page { width: min(1360px, 100%); }
.watch-layout { display: grid; grid-template-columns: minmax(0, 1fr) 300px; gap: 18px; align-items: start; }
.watch-main { min-width: 0; }
.watch-chat { position: sticky; top: 20px; display: flex; min-width: 0; }
.watch-chat :deep(.chat) { width: 100%; }

@media (max-width: 980px) {
  .watch-layout { grid-template-columns: 1fr; }
  .watch-chat { position: static; }
  .room-head { flex-direction: column; align-items: flex-start; }
}
</style>
