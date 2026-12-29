# api — 后端（Spring Boot 3 / Java 21）

状态：M1 骨架已搭（`/api/health` + Flyway V1 初始 schema）；M2 起做用户/房间/评论。

规划的分层：

- `controller/` — 只做 HTTP 参数校验与响应封装
- `service/` — 业务逻辑（用户、房间、评论、推流状态）
- `mapper/` — MyBatis-Plus / SQL
- `entity/` — 数据库实体
- `config/` — Security、WebSocket、CORS 等
- `media/` — `/internal/rtmp/on_publish` 等推流回调

约定：

- 端口 `8082`，路径前缀 `/api`
- 内部回调 `/internal/rtmp/*` 只走内网（不经主 nginx 暴露）
- WebSocket 端点 `/ws`（经主 nginx `/ganlive/ws`）
- 数据库 `ganlive`（MySQL），Flyway 管理 schema
