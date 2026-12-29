# web — 前端（Vue 3 + Vite）

状态：M6 完成。前端部署路径：`/ganlive/`。

## 页面 / 路由（history base = `/ganlive/`）

| 路由 | 说明 |
|---|---|
| `/login` | 登录（登录后回跳 `?next=/rooms/...`） |
| `/register` | 邀请码注册 → 自动登录 |
| `/rooms` | 直播间列表 + 创建直播间 |
| `/rooms/:slug` | 观看页：WHEP 播放器 + 评论（5 秒轮询直播状态） |
| `/rooms/:slug/settings` | 房主：OBS 服务器/串流密钥/复制、改标题简介、轮换密钥、删除房间 |

## 目录

- `src/router/index.js` — vue-router，`createWebHistory('/ganlive/')`，守卫先调 `/auth/me`
- `src/stores/auth.js` — 轻量 `reactive` 登录态（没引 Pinia）
- `src/api/client.js` — `fetch('/ganlive/api' + path)`，同源 cookie（HttpOnly JSESSIONID）
- `src/components/LivePlayer.vue` — WHEP：`POST /stream/<slug>/whep`（RTCPeerConnection + recvonly）
- `src/components/ChatPanel.vue` — `@stomp/stompjs` → `wss://<host>/ganlive/ws`，订阅 `/topic/rooms/<slug>`；
  发言用 REST `POST /api/rooms/<slug>/messages`，同时收到同 id 的 WS 广播会去重
- `src/views/LoginView.vue`、`RegisterView.vue`、`RoomsView.vue`、`RoomView.vue`、`RoomSettingsView.vue`
- `src/style.css` — 全局浅色主题（参考门户页面：暖灰 `#f7f7f5` 底、白毛玻璃卡片、`#2563eb` 蓝 accent）；播放器视频上仍用深色玻璃徽章/按钮保证对比

## 关键约定

- `vite.config.js`：`base: '/ganlive/'`，所以构建产物 index.html 直接是 `/ganlive/assets/...`，不依赖 nginx sub_filter
- API：`/ganlive/api/...`（主 nginx 剥前缀 → 8082 `/api/...`）
- WHEP：`/stream/<slug>/whep`（主 nginx → mediamtx 8889）
- WS：`wss://<host>/ganlive/ws`（主 nginx → 8082 `/ws`，握手要登录 cookie）
- OBS 服务器地址和 maxLiveRooms 来自 `GET /api/config`（后端按 env 的 RTMP_APP + PUBLIC_HOST 生成）
- 串流密钥填 `<slug>__<stream_key>`，不是只有 stream_key
- **部署后旧页面恢复**：`router.onError` 检测异步 chunk/CSS 加载失败 → 自动 `location.replace` 到目标路由（15 秒防抖一次）；仍失败则 `App.vue` 显示“页面版本已更新 / 刷新页面”按钮，不放任死循环
- 房间设置页每 5 秒刷新一次开播状态（只更新 room 状态，不覆盖表单）

## 开发 / 构建

```bash
npm install
npm run dev     # 启动 Vite 开发服务器（代理目标见 vite.config.js）
npm run build   # → dist/
```


