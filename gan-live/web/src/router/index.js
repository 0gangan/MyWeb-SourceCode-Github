import { createRouter, createWebHistory } from 'vue-router'
import { useAuth } from '../stores/auth.js'

// 统一账号入口在门户的 /account/；老链接（/ganlive/login、/register、/account）
// 和未登录跳转都到这里，由账号中心在登录成功后把用户送回来。
const ACCOUNT_DEFAULT_NEXT = '/ganlive/rooms'

function normalizeAccountNext(next) {
  let path = typeof next === 'string' ? next : ACCOUNT_DEFAULT_NEXT
  if (!path.startsWith('/') || path.startsWith('//')) path = ACCOUNT_DEFAULT_NEXT
  if (!path.startsWith('/ganlive/')) path = '/ganlive' + path
  const plain = path.split(/[?#]/)[0]
  // 不往老的登录/注册/账号路由回跳，避免再绕一圈
  if (plain === '/ganlive/login' || plain === '/ganlive/register' || plain === '/ganlive/account') {
    return ACCOUNT_DEFAULT_NEXT
  }
  return path
}

function externalAccountRoute(mode = '') {
  return {
    meta: { accountEntry: true },
    beforeEnter(to) {
      const next = normalizeAccountNext(to.query.next)
      const query = 'next=' + encodeURIComponent(next) + (mode ? '&mode=' + mode : '')
      window.location.replace('/account/?' + query)
      return false
    },
  }
}

// history 的 base 必须跟 vite 的 base 一致（线上是 /ganlive/）
const routes = [
  { path: '/', redirect: '/rooms' },
  { path: '/login', name: 'login', ...externalAccountRoute('login') },
  { path: '/register', name: 'register', ...externalAccountRoute('register') },
  { path: '/rooms', name: 'rooms', component: () => import('../views/RoomsView.vue') },
  { path: '/account', name: 'account', ...externalAccountRoute() },
  { path: '/rooms/:slug', name: 'room', component: () => import('../views/RoomView.vue') },
  {
    path: '/rooms/:slug/settings',
    name: 'room-settings',
    component: () => import('../views/RoomSettingsView.vue'),
  },
  { path: '/:pathMatch(.*)*', redirect: '/rooms' },
]

const router = createRouter({
  history: createWebHistory('/ganlive/'),
  routes,
  scrollBehavior: () => ({ top: 0 }),
})

// 路由守卫：非 public 页面需要登录；登录/注册/账号管理都交给门户的账号中心
router.beforeEach(async (to) => {
  const auth = useAuth()
  if (to.meta.accountEntry) return true
  if (!auth.checked) await auth.refresh()

  if (to.meta.public) return true
  if (!auth.user) {
    return { name: 'login', query: { next: to.fullPath } }
  }
  return true
})

// ===== 部署后旧页面 chunk 404 的自动恢复 =====
// 浏览器还拿着旧 index.html 时，点链接会去请求已不存在的旧异步 chunk（404），
// 导航就会失败、看起来“没反应”。这里自动刷新到目标页面拿新 index；
// 如果刷新后还是失败（网络/文件真没了），就发事件让 App.vue 显示“刷新页面”按钮，避免死循环。
const CHUNK_RELOAD_KEY = 'ganlive:chunk-reload-at'
let chunkReloadScheduled = false

function isChunkLoadError(error) {
  const message = String(error?.message || error || '')
  return /Failed to fetch dynamically imported module|Importing a module script failed|error loading dynamically imported module|Unable to preload CSS|Loading chunk .* failed/i.test(message)
}

function recoverFromChunkError(href) {
  if (chunkReloadScheduled) return
  try {
    const last = Number(sessionStorage.getItem(CHUNK_RELOAD_KEY) || 0)
    if (Date.now() - last > 15000) {
      chunkReloadScheduled = true
      sessionStorage.setItem(CHUNK_RELOAD_KEY, String(Date.now()))
      // replace：不把失败的导航塞进历史；href 由 router.resolve 生成，带 /ganlive/ base
      window.location.replace(href)
      return
    }
  } catch {
    // sessionStorage 不可用时直接降级到“刷新页面”按钮
  }
  window.dispatchEvent(new CustomEvent('ganlive:chunk-error'))
}

router.onError((error, to) => {
  if (!isChunkLoadError(error)) return
  const href = to ? router.resolve(to).href : window.location.href
  recoverFromChunkError(href)
})

// 导航成功后清掉防抖标记，下次部署还能自动刷新
router.afterEach(() => {
  chunkReloadScheduled = false
  try {
    sessionStorage.removeItem(CHUNK_RELOAD_KEY)
  } catch {
    // 忽略
  }
})

export default router
