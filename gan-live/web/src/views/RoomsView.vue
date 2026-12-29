<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowRight, Plus, RefreshCw, Video } from '@lucide/vue'
import AppHeader from '../components/AppHeader.vue'
import { api } from '../api/client.js'

const router = useRouter()
const rooms = ref([])
const loading = ref(true)
const error = ref('')
const config = ref(null)

// 每人只能有一个直播间：已经有自己的房间时，把“创建直播间”换成“管理我的直播间”
const hasOwnRoom = computed(() => rooms.value.some((room) => room.ownedByMe))
const myRoom = computed(() => rooms.value.find((room) => room.ownedByMe) || null)

const showCreate = ref(false)
const creating = ref(false)
const createError = ref('')
const createForm = reactive({ title: '', slug: '', description: '' })

async function loadRooms() {
  loading.value = true
  try {
    rooms.value = await api('/rooms')
    error.value = ''
  } catch (e) {
    error.value = e?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  loadRooms()
  api('/config').then((c) => { config.value = c }).catch(() => {})
})

function toggleCreate() {
  showCreate.value = !showCreate.value
  createError.value = ''
}

async function createRoom() {
  createError.value = ''
  if (!createForm.title.trim()) {
    createError.value = '请填写直播间标题'
    return
  }
  creating.value = true
  try {
    const payload = {
      title: createForm.title.trim(),
      description: createForm.description.trim(),
    }
    if (createForm.slug.trim()) payload.slug = createForm.slug.trim().toLowerCase()
    const room = await api('/rooms', { method: 'POST', body: payload })
    // 新房间直接去设置页拿 OBS 推流信息
    router.push({ name: 'room-settings', params: { slug: room.slug } })
  } catch (e) {
    createError.value = e?.message || '创建失败'
  } finally {
    creating.value = false
  }
}
</script>

<template>
  <div class="page">
    <AppHeader />

    <main class="page-main">
      <section class="hero">
        <div>
          <p class="eyebrow">Live rooms</p>
          <h1>全部直播间</h1>
        </div>
        <div class="hero-actions">
          <button class="btn btn-ghost btn-sm" type="button" :disabled="loading" @click="loadRooms">
            <RefreshCw :size="14" /> 刷新
          </button>
          <router-link
            v-if="hasOwnRoom && myRoom"
            class="btn btn-primary"
            :to="{ name: 'room-settings', params: { slug: myRoom.slug } }"
          >
            管理我的直播间
          </router-link>
          <button v-else-if="!showCreate" class="btn btn-primary" type="button" @click="toggleCreate">
            <Plus :size="16" /> 创建直播间
          </button>
        </div>
      </section>

      <section v-if="showCreate" class="card create-box">
        <form class="create-form" @submit.prevent="createRoom">
          <div class="create-title-row">
            <h2>新建直播间</h2>
            <button class="btn btn-ghost btn-sm" type="button" @click="showCreate = false">取消</button>
          </div>

          <div class="create-grid">
            <label class="field">
              <span>标题 *</span>
              <input v-model="createForm.title" class="input" maxlength="128" placeholder="例如：周五晚上的游戏时间" />
            </label>
            <label class="field">
              <span>房间地址（可选）</span>
              <input v-model="createForm.slug" class="input" maxlength="63" placeholder="留空自动生成，如 my-room" />
            </label>
            <label class="field create-desc">
              <span>简介（可选）</span>
              <input v-model="createForm.description" class="input" maxlength="500" placeholder="一句话介绍你的直播" />
            </label>
          </div>

          <p class="field-hint">
            房间地址会出现在播放页 URL：<code>/ganlive/rooms/&lt;slug&gt;</code>，创建后不能修改。
            只能用 3-63 位小写字母、数字、短横线。
          </p>
          <p v-if="createError" class="error-text">{{ createError }}</p>
          <div>
            <button class="btn btn-primary" type="submit" :disabled="creating">
              {{ creating ? '创建中…' : '创建并去开播' }}
              <ArrowRight v-if="!creating" :size="15" />
            </button>
          </div>
        </form>
      </section>

      <div v-if="loading && !rooms.length" class="state-box card">
        <span class="spinner"></span>
        <span>加载直播间…</span>
      </div>

      <div v-else-if="error && !rooms.length" class="state-box card">
        <p class="error-text">{{ error }}</p>
        <button class="btn btn-sm" type="button" @click="loadRooms">重试</button>
      </div>

      <div v-else-if="!rooms.length" class="empty card">
        <Video :size="30" />
        <h2>还没有直播间</h2>
        <p>点右上角“创建直播间”，拿到 OBS 推流地址就能开播。</p>
      </div>

      <div v-else class="room-grid">
        <router-link
          v-for="room in rooms"
          :key="room.slug"
          class="room-card card"
          :to="{ name: 'room', params: { slug: room.slug } }"
        >
          <div class="room-top">
            <span class="status-pill" :class="{ live: room.status === 'LIVE' }">
              <span class="dot"></span>{{ room.status === 'LIVE' ? '直播中' : '未开播' }}
            </span>
            <span class="room-owner">{{ room.ownerUsername }}</span>
          </div>
          <h3>{{ room.title }}</h3>
          <p class="room-desc">{{ room.description || '这个直播间还没有简介。' }}</p>
          <div class="room-bottom">
            <code>/{{ room.slug }}</code>
            <span v-if="room.ownedByMe" class="mine-tag">我的房间</span>
          </div>
        </router-link>
      </div>

      <p v-if="config" class="foot-note">
        由于Gan财力不足，当前最多支持{{ config.maxLiveRooms }}路同时直播
      </p>
    </main>
  </div>
</template>

<style scoped>
.hero { display: flex; align-items: flex-end; justify-content: space-between; gap: 24px; margin-bottom: 26px; }
.hero h1 { margin: 0; font-size: clamp(26px, 3.6vw, 36px); line-height: 1.2; font-weight: 650; letter-spacing: -0.015em; }
.hero-actions { display: flex; align-items: center; justify-content: flex-end; flex-wrap: wrap; gap: 10px; }

.create-box { margin-bottom: 26px; padding: 20px 22px 22px; }
.create-form { display: flex; flex-direction: column; gap: 14px; }
.create-title-row { display: flex; align-items: center; justify-content: space-between; }
.create-title-row h2 { margin: 0; font-size: 17px; }
.create-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 14px; }
.create-desc { grid-column: 1 / -1; }
.field-hint { margin: 0; color: var(--muted); font-size: 12px; line-height: 1.6; }

.room-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(270px, 1fr)); gap: 16px; }
.room-card {
  display: flex; flex-direction: column; gap: 12px; min-height: 196px; padding: 18px 18px 15px;
  transition: transform 0.45s cubic-bezier(0.2, 0.8, 0.2, 1), border-color 0.45s ease, background 0.45s ease, box-shadow 0.45s ease;
}
.room-card:hover {
  transform: translateY(-7px);
  border-color: rgba(37, 99, 235, 0.16);
  background: rgba(255, 255, 255, 0.86);
  box-shadow: 0 22px 55px rgba(0, 0, 0, 0.08);
}
.room-top { display: flex; align-items: center; justify-content: space-between; gap: 10px; }
.room-owner { color: var(--muted); font-size: 12px; }
.room-card h3 { margin: 0; font-size: 18px; line-height: 1.35; font-weight: 600; }
.room-desc { flex: 1; margin: 0; color: var(--muted); font-size: 13px; line-height: 1.65; }
.room-bottom { display: flex; align-items: center; justify-content: space-between; gap: 10px; color: var(--muted); font-size: 11.5px; }
.room-bottom code { padding: 3px 7px; border-radius: 6px; background: rgba(0, 0, 0, 0.04); }
.mine-tag { color: var(--accent); font-size: 11px; }

.empty { display: flex; flex-direction: column; align-items: center; gap: 10px; padding: 56px 20px; color: var(--muted); text-align: center; }
.empty h2 { margin: 4px 0 0; color: var(--text); font-size: 18px; }
.empty p { margin: 0; font-size: 13px; }
.foot-note { margin: 24px 0 0; text-align: center; color: #a1a1aa; font-size: 12px; }

@media (max-width: 720px) {
  .hero { flex-direction: column; align-items: flex-start; }
  .hero-actions { justify-content: flex-start; }
  .create-grid { grid-template-columns: 1fr; }
  .create-desc { grid-column: auto; }
}
</style>
