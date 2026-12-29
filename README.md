# 我的网站源码

0gangan.cn 各子项目的源码合集（单仓库）。包含前端、后端与实时/认证共享库。

## 项目一览

| 项目 | 目录 | 说明 | 技术栈 |
|---|---|---|---|
| 网站门户 | `site/portal/` | 首页、账号页、游戏列表与全站访问统计（源码，非构建产物） | 原生 HTML + CSS + JavaScript |
| 阿瓦隆 | `gan-avalong/` | 在线身份推理桌游 | React + TypeScript + Vite；Spring Boot 3 + MyBatis-Plus + WebSocket |
| 冰冷的她在醒来之前 | `gan-BSR/` | 3–6 人学院身份推理桌游（Coldher） | React + TypeScript + Vite；Spring Boot 3 + MyBatis-Plus + STOMP |
| 直播 | `gan-live/` | 直播间、评论与 OBS/WebRTC 推流 | Vue 3 + Vite；Spring Boot 3；nginx-rtmp + MediaMTX |
| 中国象棋 | `gan-xiangqi/` | 在线象棋与 AI 对弈 | React + TypeScript + Vite；Spring Boot 3 + LangChain4j |
| 统一账号服务 | `sys-server/` | 独立用户与认证服务（注册/登录/JWT/用户目录） | Spring Boot 3 + MyBatis/JDBC + MySQL + Flyway |
| 统一认证共享库 | `sys-core/` | 无状态 JWT 验签与用户目录客户端 | Java 21 / Spring Boot 3 自动配置 |
| 实时通信共享库 | `realtime-core/` | STOMP over WebSocket 基础层 | Java 21 / Spring Boot 3 自动配置 |

> 原 `local/xiangqi` 目录为空，未纳入本仓库；实际项目在 `gan-xiangqi/`。

## 目录约定

- 每个项目保留自己的 `README.md`、源码与必要资源；角色/卡牌图片位于各前端 `public/` 目录（如 `gan-avalong/awl-frontend/public/roles/`、`gan-BSR/web/public/cards/`、`gan-BSR/images/`）。
- 网站门户源码位于 `site/portal/`，部署时将其内容发布到站点根目录（`/`、`/account/`、`/games/`、`/visit.js` 等）。同级的 `site/avalon/`、`site/coldher/`、`site/ganlive/`、`site/xiangqi/` 是各前端项目的已构建部署产物，未纳入本仓库。
- 已排除所有部署脚本、运维文档、个人笔记、本地环境文件、构建产物与依赖目录。
- 仓库不包含任何真实密码、密钥或服务器地址；运行所需密钥请通过环境变量或本地未跟踪的配置文件提供。

## 本地开发

环境要求：JDK 21、Maven、Node.js（推荐 20+）与 MySQL 8。

1. 先安装共享库到本机 Maven 仓库：

   ```powershell
   cd sys-core
   mvn install
   cd ..\realtime-core
   mvn install
   ```

2. 按各项目 README 配置数据库与环境变量后启动后端、前端。数据库建表脚本位于各后端 `src/main/resources/db/`。

常用环境变量（示例，均须自行设置真实值且不要提交）：

| 变量 | 说明 |
|---|---|
| `MYSQL_HOST` / `MYSQL_PORT` / `MYSQL_DB` / `MYSQL_USER` / `MYSQL_PASSWORD` | MySQL 连接 |
| `SYS_JWT_SECRET` | 统一账号 JWT 签名密钥 |
| `SYS_INTERNAL_KEY` | 业务后端访问 sys-server 内部目录接口的密钥 |
| `SYS_SERVER_URL` | sys-server 地址（默认 `http://sys-server:8084`） |
| `SYS_INVITE_CODE` | 注册邀请码（统一账号服务） |
| `XIANGQI_AI_API_KEY` | 象棋 AI 模型 API Key（可选） |

## 许可证

除另有说明外，本仓库源码采用 [Apache License 2.0](LICENSE) 授权（Copyright 2026 0gangan）。

- 英文原文（具有法律效力）：[LICENSE](LICENSE)
- 中文参考译文：[LICENSE.zh-CN.md](LICENSE.zh-CN.md)（仅供理解参考，如中英文表述有歧义，以英文原文为准）

Apache License 2.0 的官方正文为英文，按 Apache 软件基金会的要求，分发时须保留英文原文，因此许可证正文仍保留英文原文，并另附中文参考译文。

角色与卡牌图片等素材来自用户提供的素材，仅用于本项目展示，其版权归原作者所有，不在上述开源许可范围内。
