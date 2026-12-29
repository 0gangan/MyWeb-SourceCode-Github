<script setup>
import { onBeforeUnmount, onMounted, ref } from 'vue'

// 自动刷新（router.onError）连续失败时，显示手动刷新按钮兜底
const chunkFailed = ref(false)

function onChunkError() {
  chunkFailed.value = true
}

function reloadPage() {
  window.location.reload()
}

onMounted(() => window.addEventListener('ganlive:chunk-error', onChunkError))
onBeforeUnmount(() => window.removeEventListener('ganlive:chunk-error', onChunkError))
</script>

<template>
  <router-view />

  <div v-if="chunkFailed" class="chunk-overlay" role="alertdialog" aria-modal="true" aria-labelledby="chunk-title">
    <div class="chunk-card">
      <h2 id="chunk-title">页面版本已更新</h2>
      <p>旧页面的资源文件被新版本替换了，刷新一下就能继续。</p>
      <button class="btn btn-primary" type="button" @click="reloadPage">刷新页面</button>
    </div>
  </div>
</template>

<style scoped>
.chunk-overlay {
  position: fixed; inset: 0; z-index: 9999;
  display: grid; place-items: center; padding: 20px;
  background: rgba(247, 247, 245, 0.72);
  backdrop-filter: blur(6px);
}
.chunk-card {
  width: min(380px, 100%); padding: 28px 26px; text-align: center;
  background: var(--panel-solid); border: 1px solid var(--line); border-radius: var(--radius);
  box-shadow: 0 26px 70px rgba(0, 0, 0, 0.12);
}
.chunk-card h2 { margin: 0 0 8px; font-size: 20px; font-weight: 650; }
.chunk-card p { margin: 0 0 20px; color: var(--muted); font-size: 13.5px; line-height: 1.7; }
</style>
