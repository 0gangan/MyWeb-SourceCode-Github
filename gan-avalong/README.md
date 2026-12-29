# 阿瓦隆（gan-avalong）

在线阿瓦隆身份推理桌游。前端 React + TypeScript + Vite，后端 Spring Boot 3 + MyBatis-Plus + MySQL + WebSocket；账号接入统一 `sys-server`（JWT HttpOnly Cookie `gansys_token`）。

## 目录

- `awl-backend/`：Spring Boot 后端（`com.awalong`），默认 `http://127.0.0.1:8080`，接口前缀 `/api`，WebSocket `/ws`。
- `awl-frontend/`：React 前端，开发端口 5173，`/api` 与 `/ws` 代理到本机 8080。角色图片位于 `awl-frontend/public/roles/`。

## 本地运行

1. 数据库：MySQL 8，库名 `avalon`（可用 `awl-backend/src/main/resources/db/` 下的 SQL 初始化 schema）。
2. 安装共享库：在仓库根的 `sys-core/` 执行 `mvn install`。
3. 环境变量（示例，均须自行设置真实值）：
   - `MYSQL_HOST`、`MYSQL_PORT`、`MYSQL_DB`、`MYSQL_USER`
   - 数据库密码通过 `SPRING_DATASOURCE_PASSWORD` 提供，或创建本地未跟踪的 `awl-backend/src/main/resources/local-secrets.yml`（已写入 `.gitignore`）
   - `SYS_JWT_SECRET`、`SYS_INTERNAL_KEY`、`SYS_SERVER_URL`（统一账号服务）
4. 启动后端：

   ```powershell
   cd awl-backend
   mvn spring-boot:run
   ```

5. 启动前端：

   ```powershell
   cd awl-frontend
   npm install
   npm run dev
   ```

## 界面与规则

- 创建/加入房间、准备、发牌、组队、发言、投票、任务、刺杀与结算。
- 角色说明与图片位于前端 `public/roles/`。
