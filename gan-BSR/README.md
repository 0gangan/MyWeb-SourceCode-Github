# 冰冷的她在醒来之前

3–6 人学院身份推理桌游。前端 React + TypeScript + Vite，后端 Spring Boot 3（Java 21）+ MyBatis-Plus + JWT 统一账号 + STOMP 实时广播。

## 功能

- **三种入席**：与 AI 推演、创建联机房间（邀请链接 / 房间号）、加入房间。
- **完整 14 种牌**：学生会长、班委、秀才、风纪委员、保健委员、大小姐、图书委员、新闻部、归家部、犯人、共犯者、感染者、外星人、遗体少女。3–6 人各有独立牌组配置，规则与卡面一致。
- **服务端权威裁决**：手牌、身份、防腐区、疑惑牌、私密线索全部在服务端计算；每位玩家只收到自己的手牌与私密提示，牌局状态持久化到 MySQL，后端重启后可恢复。
- **实时与容错**：STOMP 广播即时更新，HTTP 轮询兜底；断线后按账号自动回到牌桌。
- **完整结算**：按 5 级优先级判定胜者，展示遗体处理区、疑惑/拘禁与身份揭晓，支持原班人马再来一局。
- **响应式**：桌面、平板、手机均可游玩，支持触屏选牌。

## 目录

```
gan-BSR/
├─ backend/                 Spring Boot 后端（com.gancoldher）
│  ├─ src/main/java/...     controller / service / engine / entity / mapper
│  ├─ src/main/resources/   application.yml、db/schema.sql
│  ├─ src/test/java/...     ColdherEngineTest（18 个规则单测）
│  └─ Dockerfile            后端镜像（小内存 JVM 参数）
├─ web/                     React + TypeScript + Vite 前端
│  ├─ public/cards/         14 张身份牌 + 封面（来自用户提供的卡图）
│  └─ src/                  页面、牌桌、弹窗、规则、API 客户端
├─ images/                  原始卡图资产（角色名 PNG）
└─ README.md
```

## 本地开发

### 1. 数据库

需要一个 MySQL 8 实例。执行 `backend/src/main/resources/db/schema.sql` 创建 `coldher` 库中的 `ch_room` 表（也可以使用已有的本地/远程 MySQL，仅需空库 `coldher`）。

### 2. 后端

环境变量：

| 变量 | 说明 |
|---|---|
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_DB` / `MYSQL_USER` / `MYSQL_PASSWORD` | 业务库连接，库名 `coldher` |
| `SYS_JWT_SECRET` | 与 sys-server 相同的 JWT 密钥（校验 `gansys_token` Cookie） |
| `SYS_SERVER_URL` | 统一账号服务地址，线上为 `http://sys-server:8084` |
| `SYS_INTERNAL_KEY` | 调用 sys-server 内部目录接口的密钥 |

```powershell
cd gan-BSR/backend
mvn test                       # 规则单测
mvn -DskipTests package        # 生成 target/coldher-backend-0.1.0.jar
java -jar target/coldher-backend-0.1.0.jar   # 默认 http://127.0.0.1:8080/coldher
```

接口前缀 `/coldher/api`（Spring context-path=`/coldher`），WebSocket `/coldher/ws`。

### 3. 前端

```powershell
cd gan-BSR/web
npm install                    # 首次
npm run build
npm run preview -- --port 4178 # http://127.0.0.1:4178/coldher/
```

本地预览会把 `/coldher/api` 与 `/coldher/ws` 代理到本机 `127.0.0.1:18080`（见 `vite.config.ts`）；启动本地后端时请监听 18080。

## 测试与验收

- 规则单测：`cd backend && mvn test`。

## 规则与实现约定

- 最后一手自动成为身份牌，不能再主动打出或被效果移动。
- 结算按优先级 1→5：外星人（被拘禁）、感染者（防腐失败）、犯人与共犯者、学院派（遗体处理成功，学生会长/班委/秀才/风纪委员/保健委员/大小姐/图书委员/新闻部）、归家部（无胜者）。同优先级胜者都获胜。
- 秀才：犯人必须伸舌示意；持有外星人的玩家可选择伪装或沉默，秀才只看到示意者名单，不看到真假。
- 新闻部：所有仍有至少两张手牌且未锁定的玩家同时秘密传给下一位参与者；只剩一张牌的玩家不参与传递。
- 共犯者移动的是**疑惑牌**（不是防腐区牌）；原目标与新目标必须不同；卡牌归属仍记原放置者。

原始卡图来源：用户提供的《冰冷的她在醒来之前》角色图。
