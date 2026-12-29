import { reactive } from 'vue'
import { sysApi } from '../api/client.js'

// 轻量全局登录态（没引 Pinia；就一个 reactive 单例，够用了）
const state = reactive({
  user: null,
  checked: false, // 是否已经用 /api/sys/auth/me 探过一次
})

let refreshing = null

async function refresh() {
  if (refreshing) return refreshing
  refreshing = (async () => {
    try {
      state.user = await sysApi('/auth/me')
    } catch (error) {
      if (error.status === 401) state.user = null
      // 其它错误（网络抖动）不把人踢下线，交给页面报错
    } finally {
      state.checked = true
      refreshing = null
    }
  })()
  return refreshing
}

async function login({ username, password }) {
  const user = await sysApi('/auth/login', { method: 'POST', body: { username, password } })
  state.user = user
  state.checked = true
  return user
}

async function logout() {
  try {
    await sysApi('/auth/logout', { method: 'POST' })
  } finally {
    state.user = null
  }
}

const auth = {
  state,
  refresh,
  login,
  logout,
  get user() {
    return state.user
  },
  get checked() {
    return state.checked
  },
}

export function useAuth() {
  return auth
}
