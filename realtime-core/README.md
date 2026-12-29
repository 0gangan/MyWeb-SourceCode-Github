# realtime-core（0gangan 共享实时基础设施）

`com.gansys:realtime-core:0.1.0` —— 各业务后端（ganlive / avalon / xiangqi / 以后新增）共用的
STOMP over WebSocket 基础层。**只做传输与身份，不认识房间、对局、消息等业务概念。**

## 依赖

业务后端 pom 加（sys-core 也会被传递依赖；业务本身已有 spring-boot-starter-websocket 即可）：

```xml
<dependency>
    <groupId>com.gansys</groupId>
    <artifactId>realtime-core</artifactId>
    <version>0.1.0</version>
</dependency>
```

然后**删掉业务自己的** `WebSocketConfig`（`@EnableWebSocketMessageBroker` + JwtHandshakeInterceptor +
handshake handler），不再需要任何本地 WS 配置。

## 自动配置提供什么

| 类 | 作用 |
|---|---|
| `RealtimeWebSocketConfig` | 统一 STOMP 配置：端点默认 `/ws`、broker `/topic` `/queue`、app 前缀 `/app`、user 前缀 `/user`；握手用 `SysJwtHandshakeInterceptor`（sys cookie `gansys_token`） |
| `SysPrincipal` | 统一 Principal：`(userId, username)`；`getName()` 固定为 userId 字符串，`convertAndSendToUser(userId, ...)` 与浏览器 `/user/...` 订阅自动对齐 |
| `RealtimePublisher` | 业务发布抽象：`send(destination, payload)` / `sendToUser(userId, destination, payload)`；默认实现 `SimpRealtimePublisher`（SimpMessagingTemplate）。以后换 Redis/MQ 只换实现 |
| `RealtimeSessionRegistry` | 单机内存连接表：`sessionIds(userId)` / `isOnline` / `connectionCount` / `onlineUserIds`；监听 STOMP connected/disconnect 事件 |
| `RealtimeAuthorizer` | 业务实现成 Spring bean 的授权 SPI：`canSubscribe(principal, destination)` / `canSend(principal, destination)`，默认返回 true |
| `RealtimeAuthorizationInterceptor` | 客户端入站 STOMP 守卫：SUBSCRIBE/SEND 必须带 `SysPrincipal`；SEND 只允许 `/app/...`（禁止客户端直接往 `/topic` 发）；然后交给所有 `RealtimeAuthorizer`（任一返回 false 就拒绝） |

## 配置（可选，均有默认值）

```yaml
gansys:
  realtime:
    endpoint: /ws
    application-destination-prefix: /app
    user-destination-prefix: /user
    broker-destinations: [/topic, /queue]
    allowed-origin-patterns: ["*"]
```

业务侧通常不用配；nginx 仍按各业务路径把 `/ws` 转到各自后端（avalon `/ws`、ganlive `/ganlive/ws → /ws`、xiangqi `/xiangqi/ws → /ws`）。

## 业务怎么写

```java
// 发消息只依赖共享抽象，destination 命名留给自己
@Service
class MyWsService {
    private final RealtimePublisher publisher;
    MyWsService(RealtimePublisher publisher) { this.publisher = publisher; }

    void broadcast(String roomCode, MyMessage msg) {
        publisher.send("/topic/myapp/room/" + roomCode, msg);
    }
    void privateTo(Long userId, MyMessage msg) {
        publisher.sendToUser(userId, "/queue/private", msg);
    }
}

// @MessageMapping 里要取当前用户：参数加 Principal，强转 SysPrincipal
@MessageMapping("/myapp/action")
void action(Principal principal, MyRequest req) {
    SysPrincipal p = (SysPrincipal) principal; // p.userId() / p.username()
}
```

Destination 约定（新业务务必遵守）：

- 广播 `/topic/{模块namespace}/...`（如 `/topic/xq/game/{id}`）
- 应用收消息 `/app/{模块namespace}/...`
- 定向 `/user/queue/{模块}` 或 `/queue/...`

## 注意

- 现有业务（avalon / xiangqi / ganlive）的 destination 与消息体**没有改**，前端无需改动；`SysPrincipal.getName()` = userId，与旧 avalon 私有 `/user/queue/private` 路由一致。
- ganlive 的 `MessageSocketController` 以前用 `principal.getName()` 当 username，现在改为 `SysPrincipal.username()`（否则会拿到 userId）。
- `RealtimeAuthorizer` 目前只是扩展点，默认仍放行所有已登录订阅；各业务按自己的房间/对局规则补实现即可（后续可加默认拒绝策略）。
- 连接注册表是单机内存版，后续多实例可替换成 Redis 实现（接口不变）。
- 依赖关系：`realtime-core -> sys-core`；sys-core 不反向依赖 realtime-core。

## 构建

```powershell
cd realtime-core
mvn -o -DskipTests install
```

改动后要 `clean package` 重建各业务后端（avalon / xiangqi / ganlive），只 build 业务 jar 不会自动重打旧依赖。
