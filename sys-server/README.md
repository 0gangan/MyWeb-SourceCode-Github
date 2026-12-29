# sys-server — 统一账号与认证服务

独立用户与认证服务：注册（邀请码）、登录、登出、JWT 签发与校验、用户资料/改名/改密，以及供业务后端调用的内部用户目录接口。技术栈：Spring Boot 3 + Java 21 + MyBatis/JDBC + MySQL + Flyway。

## 配置

数据库连接（环境变量）：`MYSQL_HOST`、`MYSQL_PORT`、`MYSQL_DB`、`MYSQL_USER`、`MYSQL_PASSWORD`。

业务配置（环境变量）：

| 变量 | 说明 |
|---|---|
| `SYS_JWT_SECRET` | JWT 签名密钥（至少 32 字节，与各业务后端一致） |
| `SYS_INTERNAL_KEY` | 业务后端访问内部用户目录接口的密钥 |
| `SYS_INVITE_CODE` | 注册邀请码的兜底值（数据库设置优先） |
| `SYS_COOKIE_SECURE` | 登录 Cookie 是否仅 HTTPS 发送 |
| `SYS_SERVER_URL` | 服务地址（默认 `http://127.0.0.1:8084`） |

所有真实值均通过环境变量或本地未跟踪文件提供，不要提交到仓库。

## 构建与运行

```powershell
mvn -DskipTests package
java -jar target/sys-server-0.1.0.jar
```

数据库表结构由 Flyway 管理（`src/main/resources/db/migration/`）。依赖共享库 `sys-core`，首次构建前请在 `sys-core/` 执行 `mvn install`。
