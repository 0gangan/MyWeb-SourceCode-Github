<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ArrowLeft, Check, Copy, Eye, KeyRound, RefreshCw, Save, Trash2 } from '@lucide/vue'
import AppHeader from '../components/AppHeader.vue'
import { api } from '../api/client.js'

const route = useRoute()
const router = useRouter()
const slug = String(route.params.slug || '')

const room = ref(null)
const config = ref(null)
const loading = ref(true)
const error = ref('')

const form = reactive({ title: '', description: '' })
const saving = ref(false)
const saved = ref(false)
const actionError = ref('')
const busy = ref('') // '' | 'rotate' | 'delete'
const copied = ref('')
let savedTimer = null
let pollTimer = null

async function load() {
  try {
    const data = await api(`/rooms/${encodeURIComponent(slug)}`)
    room.value = data
    form.title = data.title
    form.description = data.description || ''
    error.value = ''
    if (data.ownedByMe) {
      try {
        config.value = await api('/config')
      } catch {
        // config 拿不到不影响编辑房间，OBS 信息那块会显示加载中
      }
    }
  } catch (e) {
    error.value = e?.message || '加载失败'
  } finally {
    loading.value = false
  }
}

// 每 5 秒只刷新 room（开播/下播状态），不动正在编辑的 form
async function refreshRoom() {
  if (!room.value) return
  try {
    const latest = await api(`/rooms/${encodeURIComponent(slug)}`)
    if (latest?.ownedByMe) room.value = latest
  } catch {
    // 静默失败：轮询不要打扰正在编辑的内容
  }
}

onMounted(() => {
  load()
  pollTimer = window.setInterval(refreshRoom, 5000)
})
onBeforeUnmount(() => {
  if (savedTimer) clearTimeout(savedTimer)
  if (pollTimer) clearInterval(pollTimer)
})

// 串流密钥 = <slug>__<stream_key>，一起给 OBS 的「串流密钥」字段
const streamKeyFull = computed(() =>
  room.value?.streamKey ? `${room.value.slug}__${room.value.streamKey}` : '',
)
const roomUrl = computed(() => `${window.location.origin}/ganlive/rooms/${slug}`)

async function copyText(text, key) {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    copied.value = key
    window.setTimeout(() => {
      if (copied.value === key) copied.value = ''
    }, 1600)
  } catch {
    actionError.value = '复制失败，请手动选中文本复制'
  }
}

async function save() {
  actionError.value = ''
  if (!form.title.trim()) {
    actionError.value = '标题不能为空'
    return
  }
  saving.value = true
  saved.value = false
  try {
    const updated = await api(`/rooms/${encodeURIComponent(slug)}`, {
      method: 'PATCH',
      body: { title: form.title.trim(), description: form.description },
    })
    room.value = updated
    form.title = updated.title
    form.description = updated.description || ''
    saved.value = true
    if (savedTimer) clearTimeout(savedTimer)
    savedTimer = window.setTimeout(() => { saved.value = false }, 2500)
  } catch (e) {
    actionError.value = e?.message || '保存失败'
  } finally {
    saving.value = false
  }
}

async function rotateKey() {
  if (busy.value) return
  if (!window.confirm('轮换后旧的串流密钥立即失效，OBS 里的串流密钥需要改成新的。继续？')) return
  busy.value = 'rotate'
  actionError.value = ''
  try {
    room.value = await api(`/rooms/${encodeURIComponent(slug)}/stream-key/rotate`, { method: 'POST' })
    copied.value = ''
  } catch (e) {
    actionError.value = e?.message || '轮换失败'
  } finally {
    busy.value = ''
  }
}

async function removeRoom() {
  if (busy.value) return
  if (!window.confirm(`确认删除直播间「${room.value.title}」吗？评论会一起删除，不能恢复。`)) return
  busy.value = 'delete'
  actionError.value = ''
  try {
    await api(`/rooms/${encodeURIComponent(slug)}`, { method: 'DELETE' })
    router.replace('/rooms')
  } catch (e) {
    actionError.value = e?.message || '删除失败'
  } finally {
    busy.value = ''
  }
}
</script>

<template>
  <div class="page">
    <AppHeader />

    <main class="page-main">
      <router-link class="back-link" :to="{ name: 'room', params: { slug } }">
        <ArrowLeft :size="15" /> 返回直播间
      </router-link>

      <div v-if="loading" class="state-box card">
        <span class="spinner"></span>
        <span>加载房间设置…</span>
      </div>

      <div v-else-if="!room" class="state-box card">
        <h2>找不到这个直播间</h2>
        <p class="muted">{{ error }}</p>
        <router-link class="btn btn-sm" to="/rooms">回到直播间列表</router-link>
      </div>

      <div v-else-if="!room.ownedByMe" class="state-box card">
        <h2>只有房主能管理这个直播间</h2>
        <p class="muted">你可以回直播间观看，或请房主来设置。</p>
        <router-link class="btn btn-sm" :to="{ name: 'room', params: { slug } }">回直播间</router-link>
      </div>

      <template v-else>
        <header class="settings-head">
          <div>
            <p class="eyebrow">Room settings</p>
            <h1>{{ room.title }}</h1>
            <p class="muted">管理直播信息、OBS 推流密钥。</p>
          </div>
          <span class="status-pill" :class="{ live: room.status === 'LIVE' }">
            <span class="dot"></span>{{ room.status === 'LIVE' ? '直播中' : '未开播' }}
          </span>
        </header>

        <div class="settings-grid">
          <section class="card panel-info">
            <h2><KeyRound :size="17" /> OBS 开播信息</h2>
            <p class="panel-sub">OBS → 设置 → 直播 → 服务选“自定义…”，服务器和串流密钥照下面填。</p>

            <div class="kv">
              <div class="kv-row">
                <div class="kv-label">服务器</div>
                <div class="kv-value"><code>{{ config?.rtmpServer || '加载中…' }}</code></div>
                <button class="btn btn-ghost btn-sm" type="button" @click="copyText(config?.rtmpServer, 'server')">
                  <Check v-if="copied === 'server'" :size="14" /><Copy v-else :size="14" />
                  {{ copied === 'server' ? '已复制' : '复制' }}
                </button>
              </div>

              <div class="kv-row">
                <div class="kv-label">串流密钥</div>
                <div class="kv-value"><code class="key">{{ streamKeyFull }}</code></div>
                <button class="btn btn-ghost btn-sm" type="button" @click="copyText(streamKeyFull, 'key')">
                  <Check v-if="copied === 'key'" :size="14" /><Copy v-else :size="14" />
                  {{ copied === 'key' ? '已复制' : '复制' }}
                </button>
              </div>

              <div class="kv-row">
                <div class="kv-label">观看地址</div>
                <div class="kv-value"><code>{{ roomUrl }}</code></div>
                <button class="btn btn-ghost btn-sm" type="button" @click="copyText(roomUrl, 'url')">
                  <Check v-if="copied === 'url'" :size="14" /><Copy v-else :size="14" />
                  {{ copied === 'url' ? '已复制' : '复制' }}
                </button>
              </div>
            </div>

            <p class="hint">
              串流密钥 = <code>&lt;slug&gt;__&lt;stream_key&gt;</code>，不要只填 stream_key 部分。
              建议 OBS 视频 H.264、音频 AAC、关键帧间隔 1–2 秒；没开播时观众会看到“等待开播”。
            </p>

            <div class="panel-actions">
              <button class="btn btn-sm" type="button" :disabled="busy === 'rotate'" @click="rotateKey">
                <RefreshCw :size="14" /> {{ busy === 'rotate' ? '轮换中…' : '轮换串流密钥' }}
              </button>
              <router-link class="btn btn-ghost btn-sm" :to="{ name: 'room', params: { slug } }">
                <Eye :size="14" /> 查看直播间
              </router-link>
            </div>
          </section>

          <section class="card panel-edit">
            <h2>编辑直播间信息</h2>
            <form class="edit-form" @submit.prevent="save">
              <label class="field">
                <span>标题</span>
                <input v-model="form.title" class="input" maxlength="128" />
              </label>
              <label class="field">
                <span>简介</span>
                <textarea v-model="form.description" class="textarea" maxlength="500" placeholder="一句话介绍你的直播"></textarea>
              </label>
              <div class="edit-actions">
                <button class="btn btn-primary btn-sm" type="submit" :disabled="saving">
                  <Save :size="14" /> {{ saving ? '保存中…' : '保存' }}
                </button>
                <span v-if="saved" class="ok-text">已保存</span>
              </div>
            </form>
          </section>
        </div>

        <p v-if="actionError" class="error-text action-error">{{ actionError }}</p>

        <section class="card danger-zone">
          <div>
            <h2>删除直播间</h2>
            <p class="muted">房间的评论也会一起删除，不可恢复。</p>
          </div>
          <button class="btn btn-danger btn-sm" type="button" :disabled="busy === 'delete'" @click="removeRoom">
            <Trash2 :size="14" /> {{ busy === 'delete' ? '删除中…' : '删除直播间' }}
          </button>
        </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.settings-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; margin-bottom: 24px; }
.settings-head h1 { margin: 0 0 8px; font-size: clamp(24px, 3vw, 30px); line-height: 1.25; font-weight: 650; }
.settings-head p { margin-bottom: 0; font-size: 13.5px; }
.settings-head .muted { color: #000; }

.settings-grid { display: grid; grid-template-columns: 1.15fr 0.85fr; gap: 18px; align-items: start; }
.settings-grid h2 { display: flex; align-items: center; gap: 8px; margin: 0 0 8px; font-size: 16px; font-weight: 600; }
.panel-info, .panel-edit { padding: 20px 22px 22px; }
.panel-sub { margin: 0 0 16px; color: var(--muted); font-size: 12.5px; line-height: 1.65; }

.kv { display: flex; flex-direction: column; gap: 8px; }
.kv-row {
  display: grid; grid-template-columns: 74px minmax(0, 1fr) auto; align-items: center; gap: 10px;
  padding: 9px 11px; border-radius: 10px; border: 1px solid var(--line); background: rgba(255, 255, 255, 0.55);
}
.kv-label { font-size: 12px; color: var(--muted); }
.kv-value code { display: block; font-size: 12px; line-height: 1.6; word-break: break-all; color: #3f3f46; }
.kv-value code.key { color: var(--accent); }
.hint { margin: 14px 0 0; padding: 10px 12px; border-radius: 10px; border: 1px solid rgba(37, 99, 235, 0.1); background: rgba(37, 99, 235, 0.045); font-size: 12px; line-height: 1.7; color: #52525b; }
.hint code { color: var(--accent); }
.panel-actions { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 16px; }

.edit-form { display: flex; flex-direction: column; gap: 14px; }
.edit-actions { display: flex; align-items: center; gap: 12px; }

.action-error { margin: 14px 2px 0; }
.danger-zone {
  display: flex; align-items: center; justify-content: space-between; gap: 18px;
  margin-top: 22px; padding: 18px 22px; border-color: rgba(225, 29, 72, 0.18);
}
.danger-zone h2 { margin: 0 0 5px; font-size: 15px; font-weight: 600; }
.danger-zone p { margin: 0; font-size: 12.5px; }

@media (max-width: 900px) {
  .settings-grid { grid-template-columns: 1fr; }
  .settings-head { flex-direction: column; }
  .kv-row { grid-template-columns: 1fr auto; }
  .kv-label { grid-column: 1 / -1; }
  .danger-zone { flex-direction: column; align-items: flex-start; }
}
</style>
