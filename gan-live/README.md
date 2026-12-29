# ganlive

ganlive = 直播 + 房间 + 评论 + 用户系统（中型项目，自用，≤5 路并发）。

## 分层（谁负责什么）

| 层 | 目录 | 职责 |
|---|---|---|
| 前端 | `web/` | Vue3 + Vite SPA：登录、房间列表、房间页（播放器 + 评论）、房主设置 |
| 后端 | `api/` | Spring Boot 3：用户、房间、评论、推流回调；MySQL |
| 媒体 | `media/` | OBS RTMP 接入（nginx-rtmp）+ 每路 ffmpeg 音频转 Opus + mediamtx WebRTC(WHEP) |

**层间只通过这些约定交互：**

- 浏览器 → 后端：`/ganlive/api/`（REST）、`/ganlive/ws`（WebSocket/STOMP）
- 浏览器 → 媒体：`/stream/<slug>/whep`（WHEP）
- nginx-rtmp → 后端：`/internal/rtmp/on_publish`、`on_publish_done`（仅内网，不暴露）
- 前端 dist 由主 nginx（releases + symlink）提供；**media 镜像不再构建/托管前端**

## 当前状态

- M0 ✅ 媒体多路改造（exec_push / all_others / nginx /stream 剥前缀，5 路验证）
- M1 ✅ Spring Boot 骨架 + Flyway V1 + `/api/health` + nginx `/ganlive/api/`、`/ganlive/ws`
- M2 ✅ 用户系统：邀请码注册、登录/登出/me，Spring Security + BCrypt + HttpOnly session
- M3 ✅ 房间：CRUD、slug 自动生成、stream_key（仅房主可见）、房主权限、key 轮换
- M4 ✅ 推流回调：on_publish / on_publish_done、`slug__stream_key` 流名、5 路上限、LIVE/OFFLINE
- M5 ✅ 评论：REST 历史/发言 + STOMP WebSocket `/ws`、`/topic/rooms/{slug}` 实时广播
- M6 ✅ Vue3 前端：登录/注册、房间列表/创建、WHEP 播放器、评论、房间设置（OBS 信息/轮换 key/删除）→ 已上线 `/ganlive/`
- MVP 功能完成 🎉（M0–M6）；后续可做：持久化 session、CSRF、限流、更多 UX 打磨
