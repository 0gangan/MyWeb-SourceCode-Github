# sys-core — 统一认证共享库

`com.gansys:sys-core:0.2.0`，Java 21 / Spring Boot 3 自动配置。供 `sys-server`、`gan-avalong`、`gan-live`、`gan-xiangqi` 等业务后端复用：

- `SysJwtService`：HS256 JWT 签发、解析与校验（`pwv` 密码版本摘要，改密后旧 token 失效）。
- `SysJwtAuthFilter` / `SysAuthService`：从 HttpOnly Cookie（默认 `gansys_token`）解析当前用户并写入 Spring Security 上下文。
- `SysDirectory` / `HttpSysDirectoryClient`：调用 `sys-server` 内部用户目录接口，按 `SYS_INTERNAL_KEY` 鉴权。

## 配置

```yaml
sys:
  jwt:
    secret: ${SYS_JWT_SECRET:}        # 至少 32 字节，必须由环境变量提供
    ttl-seconds: 604800
    cookie-name: gansys_token
  internal-key: ${SYS_INTERNAL_KEY:}
  server-url: ${SYS_SERVER_URL:http://127.0.0.1:8084}
```

## 构建

```powershell
mvn install
```

安装到本机 Maven 仓库后，其他后端项目即可依赖 `com.gansys:sys-core:0.2.0`。仓库中不包含任何真实密钥。
