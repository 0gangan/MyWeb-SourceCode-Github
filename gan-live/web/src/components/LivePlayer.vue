<script setup>
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { Expand, RefreshCw, Volume2, VolumeX } from '@lucide/vue'

const props = defineProps({
  slug: { type: String, required: true },
  live: { type: Boolean, default: false },
})

const video = ref(null)
const status = ref('等待开播')
const connecting = ref(false)
const playing = ref(false)
const error = ref('')
const muted = ref(true)

let peerConnection = null
let attempt = 0 // 用来忽略旧的/被取消的连接回调
let mounted = false

function closePlayer() {
  attempt++
  if (peerConnection) {
    try {
      peerConnection.close()
    } catch {
      // 连接可能已经关了，忽略
    }
    peerConnection = null
  }
  if (video.value) video.value.srcObject = null
  playing.value = false
  connecting.value = false
}

// 等 ICE candidate 收集完（最多 1.5s），和旧 LiveWeb 的做法一致
function waitForIceGathering(connection) {
  return new Promise((resolve) => {
    const deadline = Date.now() + 1500
    const tick = () => {
      if (connection.iceGatheringState === 'complete' || Date.now() >= deadline) {
        resolve()
      } else {
        window.setTimeout(tick, 40)
      }
    }
    tick()
  })
}

async function connect() {
  closePlayer()
  const myAttempt = attempt
  error.value = ''
  playing.value = false

  if (!props.live) {
    status.value = '等待开播'
    return
  }

  const videoEl = video.value
  if (!videoEl) return

  connecting.value = true
  status.value = '正在建立低延迟连接'

  try {
    const connection = new RTCPeerConnection()
    peerConnection = connection

    connection.addTransceiver('video', { direction: 'recvonly' })
    connection.addTransceiver('audio', { direction: 'recvonly' })

    connection.addEventListener('track', (event) => {
      if (myAttempt !== attempt) return
      videoEl.srcObject = event.streams[0]
      playing.value = true
      connecting.value = false
      status.value = '直播中'
      videoEl.play().catch(() => {})
    })

    connection.addEventListener('connectionstatechange', () => {
      if (myAttempt !== attempt || !peerConnection) return
      if (['failed', 'disconnected', 'closed'].includes(connection.connectionState)) {
        playing.value = false
        status.value = '连接中断'
        error.value = '视频连接已断开，可以点“重新连接”'
      }
    })

    const offer = await connection.createOffer()
    await connection.setLocalDescription(offer)
    await waitForIceGathering(connection)

    // WHEP 路径：/stream/<slug>/whep（主 nginx → mediamtx 8889/<slug>/whep）
    const response = await fetch(
      `${window.location.origin}/stream/${encodeURIComponent(props.slug)}/whep`,
      {
        method: 'POST',
        headers: { 'Content-Type': 'application/sdp' },
        body: connection.localDescription.sdp,
      },
    )

    if (!response.ok) {
      let detail = ''
      const text = await response.text().catch(() => '')
      try {
        const json = JSON.parse(text)
        detail = json.error || json.message || ''
      } catch {
        detail = text.trim().slice(0, 120)
      }
      throw new Error(detail || `服务返回 ${response.status}`)
    }

    const answer = await response.text()
    if (myAttempt !== attempt) return
    await connection.setRemoteDescription({ type: 'answer', sdp: answer })
  } catch (e) {
    if (myAttempt !== attempt) return
    connecting.value = false
    playing.value = false
    error.value = e?.message || '连接失败'
    status.value = '连接失败'
  }
}

function toggleMute() {
  muted.value = !muted.value
  if (video.value) video.value.muted = muted.value
}

function isIOSDevice() {
  // iPhone / iPad：iPadOS 的 UA 可能是 MacIntel + 触摸屏
  return /iPad|iPhone|iPod/.test(navigator.userAgent)
    || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1)
}

function toggleFullscreen() {
  const videoEl = video.value
  const shell = videoEl?.closest('.player-shell')

  // iPhone Safari 不支持 element.requestFullscreen，只能用 <video> 自带的全屏
  if (isIOSDevice() && typeof videoEl?.webkitEnterFullscreen === 'function') {
    try {
      videoEl.webkitEnterFullscreen()
    } catch {
      // 原生全屏被拒绝时静默失败（例如没有视频源）
    }
    return
  }

  // 标准 Fullscreen API（桌面浏览器 / 支持的 iPadOS）
  if (document.fullscreenElement) {
    document.exitFullscreen?.().catch(() => {})
    return
  }
  if (shell?.requestFullscreen) {
    shell.requestFullscreen().catch(() => {
      // 被权限/策略拒绝时退回视频原生全屏
      try {
        videoEl?.webkitEnterFullscreen?.()
      } catch {
        // 忽略
      }
    })
    return
  }

  // 旧版 Safari 的带前缀全屏，最后退化到视频原生全屏
  if (shell?.webkitRequestFullscreen) {
    shell.webkitRequestFullscreen()
    return
  }
  if (typeof videoEl?.webkitEnterFullscreen === 'function') {
    try {
      videoEl.webkitEnterFullscreen()
    } catch {
      // 忽略
    }
  }
}

onMounted(() => {
  mounted = true
  if (props.live) connect()
})

watch(
  () => [props.live, props.slug],
  ([live]) => {
    if (!mounted) return
    if (live) connect()
    else closePlayer()
  },
)

onBeforeUnmount(closePlayer)
</script>

<template>
  <div class="player-wrap">
    <div class="player-shell" :class="{ 'is-live': live && playing }">
      <video
        ref="video"
        :muted="muted"
        autoplay
        playsinline
        @click="toggleMute"
      ></video>

      <div class="player-top">
        <span class="live-badge" :class="{ on: live && playing }">
          <span class="live-dot"></span>
          {{ !live ? 'OFFLINE' : playing ? 'LIVE' : connecting ? 'CONNECTING' : 'STANDBY' }}
        </span>
        <span class="room-slug">/{{ slug }}</span>
      </div>

      <div v-if="!live" class="player-cover">
        <div class="cover-signal" aria-hidden="true">● ○ ○</div>
        <strong>主播还没有开播</strong>
        <span>页面会自动检测，开播后即可观看</span>
      </div>

      <div v-else-if="error" class="player-cover soft">
        <strong>视频连接不上</strong>
        <span>{{ error }}</span>
        <button type="button" class="btn btn-primary btn-sm" @click="connect">重新连接</button>
      </div>

      <div v-else-if="connecting" class="player-cover soft">
        <span class="spinner"></span>
        <strong>正在建立低延迟连接…</strong>
      </div>

      <div class="player-actions">
        <button type="button" :title="muted ? '取消静音' : '静音'" @click="toggleMute">
          <VolumeX v-if="muted" :size="17" />
          <Volume2 v-else :size="17" />
        </button>
        <button type="button" title="全屏" @click="toggleFullscreen">
          <Expand :size="17" />
        </button>
        <button type="button" title="重新连接" :disabled="!live" @click="connect">
          <RefreshCw :size="17" />
        </button>
      </div>
    </div>
    <p class="player-note">
      <span class="note-dot" :class="{ on: playing }"></span>
      {{ status }}
    </p>
  </div>
</template>

<style scoped>
.player-wrap { display: flex; flex-direction: column; gap: 10px; }
.player-shell {
  position: relative; aspect-ratio: 16 / 9; overflow: hidden;
  border-radius: 18px; border: 1px solid var(--line);
  background: #0b1220; box-shadow: 0 22px 55px rgba(15, 23, 42, 0.16);
}
.player-shell:fullscreen { border-radius: 0; width: 100%; height: 100%; }
.player-shell:-webkit-full-screen { border-radius: 0; width: 100%; height: 100%; }
.player-shell video {
  display: block; width: 100%; height: 100%; object-fit: contain;
  background: #0b1220;
}
.player-top {
  position: absolute; top: 14px; left: 14px; right: 14px; z-index: 2;
  display: flex; align-items: center; justify-content: space-between; gap: 10px;
  pointer-events: none;
}
.live-badge {
  display: inline-flex; align-items: center; gap: 6px; padding: 5px 10px;
  border-radius: 999px; border: 1px solid rgba(255, 255, 255, 0.22);
  background: rgba(4, 11, 14, 0.55); color: #e2e8f0;
  font-size: 10.5px; font-weight: 700; letter-spacing: 0.14em;
  backdrop-filter: blur(8px);
}
.live-badge.on { color: #fff; border-color: rgba(251, 113, 133, 0.55); background: rgba(251, 113, 133, 0.16); }
.live-dot { width: 6px; height: 6px; border-radius: 50%; background: #94a3b8; }
.live-badge.on .live-dot { background: #fb7185; box-shadow: 0 0 0 3px rgba(251, 113, 133, 0.2); }
.room-slug {
  font-family: ui-monospace, SFMono-Regular, Consolas, monospace;
  font-size: 11.5px; color: #e2e8f0; padding: 5px 10px; border-radius: 999px;
  background: rgba(4, 11, 14, 0.5); backdrop-filter: blur(8px);
}
.player-cover {
  position: absolute; inset: 0; z-index: 1;
  display: grid; place-content: center; justify-items: center; gap: 10px;
  padding: 24px; text-align: center; color: var(--text);
  background: radial-gradient(circle at 50% 45%, #eef2ff, #f7f7f5 72%);
}
.player-cover.soft { background: rgba(248, 250, 252, 0.88); backdrop-filter: blur(6px); }
.player-cover strong { font-size: 17px; font-weight: 600; }
.player-cover span { max-width: 300px; color: var(--muted); font-size: 13px; }
.cover-signal { color: var(--accent); letter-spacing: 0.25em; font-size: 12px; opacity: 0.8; }
.player-actions { position: absolute; right: 14px; bottom: 14px; z-index: 2; display: flex; gap: 6px; }
.player-actions button {
  display: grid; place-items: center; width: 36px; height: 36px;
  border-radius: 10px; border: 1px solid rgba(255, 255, 255, 0.22);
  background: rgba(4, 11, 14, 0.55); color: #f1f5f9; backdrop-filter: blur(8px);
}
.player-actions button:hover:not(:disabled) { color: #93c5fd; border-color: rgba(147, 197, 253, 0.6); }
.player-actions button:disabled { opacity: 0.4; cursor: not-allowed; }
.player-note { display: flex; align-items: center; gap: 7px; margin: 0; font-size: 12.5px; color: var(--muted); }
.note-dot { width: 6px; height: 6px; border-radius: 50%; background: #a1a1aa; }
.note-dot.on { background: var(--accent); box-shadow: 0 0 0 3px rgba(37, 99, 235, 0.14); }
.note-sep { opacity: 0.4; }
</style>
