<script setup>
import { computed, ref, watch } from 'vue'
import { ArrowLeft, LogOut, Radio } from '@lucide/vue'
import { useAuth } from '../stores/auth.js'

const auth = useAuth()
const accountUrl = '/account/?next=' + encodeURIComponent('/ganlive/rooms')
const avatarFailed = ref(false)
const initial = computed(() => (Array.from((auth.user?.username || '').trim())[0] || 'G').toUpperCase())
const showAvatarImage = computed(() => Boolean(auth.user?.avatar) && !avatarFailed.value)

watch(() => auth.user?.avatar, () => {
  avatarFailed.value = false
})

function onAvatarError() {
  avatarFailed.value = true
}

// 退出登录：调统一的 sys 服务清 cookie，再去账号中心显示登录表单
async function logout() {
  try {
    await auth.logout()
  } catch {
    // 就算退出接口失败，本地登录态也已被清掉，统一账号入口会重新确认 cookie
  }
  window.location.assign('/account/?next=' + encodeURIComponent('/ganlive/rooms'))
}
</script>

<template>
  <header class="site-header">
    <router-link to="/rooms" class="brand" aria-label="GAN LIVE 首页">
      <span class="brand-mark" aria-hidden="true"><i></i><i></i><i></i></span>
      <span>GAN <b>LIVE</b></span>
    </router-link>

    <nav v-if="auth.user" class="header-nav">
      <a href="/" class="nav-link portal-link"><ArrowLeft :size="15" /> 返回导航</a>
      <router-link to="/rooms" class="nav-link"><Radio :size="16" /> 房间</router-link>
      <a :href="accountUrl" class="account-menu" :aria-label="'账号中心，当前用户：' + auth.user.username" title="前往账号中心">
        <span class="account-avatar" aria-hidden="true">
          <img v-if="showAvatarImage" :src="auth.user.avatar" alt="" @error="onAvatarError">
          <template v-else>{{ initial }}</template>
        </span>
        <span class="account-name">{{ auth.user.username }}</span>
      </a>
      <button class="btn btn-ghost btn-sm" type="button" @click="logout">
        <LogOut :size="15" /> 退出
      </button>
    </nav>
  </header>
</template>
