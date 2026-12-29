# 中国象棋（独立包）

“Gan 游戏”下的中国象棋在线对局，和 `gan-avalong`（阿瓦隆）完全分开：

- 独立前端：`gan-xiangqi/web` → 部署到 `/xiangqi/`
- 独立后端：`gan-xiangqi/backend` → 容器 `xiangqi-backend`，本机 `127.0.0.1:8083`
- 独立数据库：RDS MySQL 的 `xiangqi` 库（表 `xq_room` / `xq_game` / `xq_move`）
- 用户系统：独立账号服务 `sys-server`（`gansys` 库）统一管理；本服务只验 JWT，不再挂载登录/注册接口。
  - JWT HttpOnly cookie `gansys_token`（Path=/）在门户、阿瓦隆、ganlive、象棋之间共用；前端账号请求统一走 `/api/sys/auth/*`
  - 后端由 `com.gansys:sys-core:0.2.0` 验签；显示昵称经内网 HTTP 用户目录（`SYS_SERVER_URL` + `SYS_INTERNAL_KEY`）查询，不读 `gansys` 库
  - `/xiangqi/api/sys/auth/*` 已退役（旧地址未登录为 401，没有登录 Controller）

## 功能

- 创建房间（6 位数字房间码，创建者执红 / 房主），凭房间码加入（执黑）
- 等待房间实时同步；满 2 人后房主开始；离开 / 房主转移
- 标准中国象棋规则（后端权威校验）：
  - 车、马（蹩马腿）、相/象（塞象眼、不过河）、仕/士、帅/将（九宫、将帅照面）、炮（隔山打牛）、兵/卒（过河横走）
  - 任何走法都不能送将 / 暴露将帅照面；被将军方必须应将
  - 将死、困毙（无子可走即负）、认输、60 回合无吃子判和
- 合法落点高亮、可吃子提示、上一步标记、将军提示与将帅脉冲提示、中文棋谱（最新着法在最上方，新棋自动回到顶部）、黑方视角自动翻转棋盘
- 走棋手感：点选己方棋子时棋子顺着单一曲线轻抬，微微前倾变宽并投下悬空阴影，不做回弹摇晃；玩家即使立刻点落点也至少等 0.3 秒再提交，保证拿子姿态看得清。落子时出现扩散涟漪，棋盘边缘不会被抬起效果裁切；系统开启“减少动态效果”时停用位移动画
- 悔棋协商：走过棋的一方可申请悔棋，对手同意后才生效；申请人的最近一步若已被应招，则连同应招一并回退。待回应期间暂停落子，对手可拒绝、申请人可撤销；回退后棋盘、轮次、上一步标记、棋谱与无吃子计数保持一致
- 人机对弈：登录后可直接约战「AI小淦」棋手（入门 / 进阶 / 高手三档）。真实用户执红、AI 执黑；人机局复用同一套 6 位房间码、棋局与走子规则。AI 思考时悔棋会立即撤回玩家最近一手，已应招则连同应招一并撤回，迟到的模型结果不会自动落子。AI 应招到达后先原位拿起棋子、停留 0.6 秒再落下：期间保持上一手棋谱、锁定玩家操作，终局也在落定后才揭晓；玩家的 0.3 秒保护不变
- 对局状态每一步落库，重启不丢；对局页有 WebSocket 实时广播 + 轮询兜底
- 响应式布局，手机可下棋

## 本地开发

需要先安装 `sys-core` 到本机 Maven 仓库（改过 sys-core 时）：

```powershell
cd sys-core
mvn -o -q -DskipTests install
```

后端需要环境变量：`MYSQL_HOST/MYSQL_PORT/MYSQL_DB=xiangqi/MYSQL_USER/MYSQL_PASSWORD`、`SYS_JWT_SECRET`（与 sys-server / ganlive / avalon 相同）、`SYS_SERVER_URL=http://sys-server:8084`、`SYS_INTERNAL_KEY`（与 sys-server 相同）；容器需在 `gansys_net` 网络。

后端统一使用 Lombok 消除样板代码：持久化实体、请求/响应对象用 `@Data`（需要无参构造时配合 `@NoArgsConstructor`），依赖注入与不可变配置用 `@RequiredArgsConstructor` + `final` 字段，纯静态工具用 `@UtilityClass`，日志用 `@Slf4j`。不可变值对象（如走子、棋局快照、事件等）保留 Java `record`，不为了注解改写成可变 POJO。

```powershell
cd gan-xiangqi/backend
mvn test
mvn -o -DskipTests clean package

cd ..\web
npm install
npm run dev      # Vite 5174，/xiangqi/api 与 /xiangqi/ws 代理到本机 8083
```

数据库首次初始化：

```sql
CREATE DATABASE IF NOT EXISTS xiangqi DEFAULT CHARSET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE xiangqi;
SOURCE backend/src/main/resources/db/schema.sql;
```

已有的库升级时执行 `backend/src/main/resources/db/20261226_add_undo_request.sql`（只新增可空列 `xq_game.undo_request_user_id`，不影响历史对局）；应用启动不会自动执行该迁移。

## AI 棋手（LangChain4j）

`gan-xiangqi/backend` 已接入 **LangChain4j 1.25.0**：`ChatModel` 使用 OpenAI 兼容协议，经 `AiServices` 代理成 `XiangqiAiAssistant`，由 `LangChainMoveAdvisor` 负责构造局面提示、解析选子、校验输出。模型只负责从后端给出的**合法着法编号**中选一手；落子前仍由原象棋引擎重新校验，并沿用原来的房间锁、棋谱、悔棋、认输与 WebSocket 广播。

- **无密钥也能下**：默认使用内置本地棋力引擎（入门深度 1 / 进阶深度 3 / 高手深度 5 + 静态搜索）。未配置密钥、模型超时、网络错误、返回非法/越界着法或空内容时都会自动回退到本地引擎，不会把错误局面写进对局。
- **并发保护**：AI 回合在锁外思考、每局串行；落子时同时校验手数、棋盘 FEN、行棋方与悔棋状态，因此思考期间悔棋、重开或旧请求迟到都不会产生“幽灵落子”。服务重启后会自动恢复轮到 AI 的未完成对局。
- **身份与房间**：AI 使用保留的负数座位 ID（`-101/-102/-103`）作为黑方，不占用也不修改 `sys` 账号；玩家仍是原 `gansys_token` 登录的真实用户（执红），人机房间沿用自己的 6 位房间码和 `xq_*` 表，不需要新的数据库迁移。
- **隐私**：只在配置了 `XIANGQI_AI_API_KEY` 且 `XIANGQI_AI_LLM_ENABLED` 为真时向外发送请求；发送内容是当前局面 FEN、最近棋谱与合法着法列表，不包含 JWT、账号或密钥；接口响应、日志和前端不会返回密钥。

### 配置

生产环境把变量写入服务器上的 `xiangqi-backend.env` 后重建并重启 `xiangqi-backend`（不要提交真实密钥）：

| 变量 | 默认值 | 说明 |
|---|---|---|
| `XIANGQI_AI_LLM_ENABLED` | `true` | 大模型选子的总开关；`false` 时仅使用本地棋力引擎 |
| `XIANGQI_AI_API_KEY` | 空（也兼容 `DEEPSEEK_API_KEY`） | 模型 API Key；为空时完全在本地决策，不发起外网请求 |
| `XIANGQI_AI_BASE_URL` | `https://api.deepseek.com/v1` | OpenAI 兼容端点，可换 DeepSeek / 通义兼容模式 / Ollama / vLLM 等 |
| `XIANGQI_AI_MODEL` | `deepseek-chat` | 模型名，随端点配置 |
| `XIANGQI_AI_TIMEOUT_SECONDS` | `25` | 单次模型调用超时；超时自动回退本地引擎 |
| `XIANGQI_AI_MAX_RETRIES` | `0` | LangChain4j 请求重试次数；默认不重试以控制等待时间 |
| `XIANGQI_AI_TEMPERATURE` | `0.2` | 采样温度（内部限制在 0–2） |
| `XIANGQI_AI_MIN_THINK_MILLIS` | `350` | 本地快引擎的最短思考展示时间；不影响合法性与调度 |
| `XIANGQI_AI_RECOVER_INTERVAL_MS` | `3000` | 进行中 AI 回合的自愈扫描间隔 |

例如接入 DeepSeek 只需在服务器 env 文件补充（值用真实 key 替换）：

```dotenv
XIANGQI_AI_API_KEY=<your-key>
XIANGQI_AI_BASE_URL=https://api.deepseek.com/v1
XIANGQI_AI_MODEL=deepseek-chat
```

前端大厅的「人机对弈」面板由 `/api/ai/info` 驱动：配置了 key 时显示 LangChain4j 已启用，未配置时如实显示本地棋力引擎就绪。本地 QA 可用 OpenAI 兼容 mock 验证 LangChain4j 请求头、模型名、提示词、选子解析、超时回退及迟到响应丢弃。


nginx 路由（主配置）：`/xiangqi/` 静态（本机 upstream `127.0.0.1:8103`），`/xiangqi/api/` → `127.0.0.1:8083/api/`，`/xiangqi/ws` → `127.0.0.1:8083/ws`（WebSocket 升级）。游戏列表 `/games/` 的“中国象棋”卡片指向 `/xiangqi/`。

## 主要接口

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/room/create` | 创建房间（房主执红） |
| POST | `/api/room/join` | `{roomCode}` 加入（执黑） |
| GET | `/api/room/{roomCode}` | 房间状态 |
| POST | `/api/room/leave` | `{roomCode}` 离开等待房间 |
| POST | `/api/game/start` | `{roomId}` 房主开局 |
| GET | `/api/game/{gameId}` | 对局详情（棋盘、合法走法、棋谱） |
| POST | `/api/game/{gameId}/move` | `{fromRow,fromCol,toRow,toCol}` 落子 |
| POST | `/api/game/{gameId}/undo/request` | 申请悔棋（需已走过棋、当前无待处理申请） |
| POST | `/api/game/{gameId}/undo/respond` | `{accept}` 对手同意或拒绝悔棋申请 |
| POST | `/api/game/{gameId}/undo/cancel` | 申请人撤销自己的悔棋申请 |
| POST | `/api/game/{gameId}/resign` | 认输 |
| GET | `/api/ai/info` | AI 棋手能力、当前模型名与三档难度（不含密钥） |
| POST | `/api/ai/games` | `{level}` 创建人机房间并开局（`BEGINNER`/`INTERMEDIATE`/`MASTER`，缺省为 `INTERMEDIATE`） |
| POST | `/api/ai/start` | `{roomId}` 由原房主恢复自己的 AI 对局 |
| GET | `/api/health` | 健康检查 |

所有房间 / 对局接口都从 sys JWT cookie 解析当前用户，不接受客户端 userId。
