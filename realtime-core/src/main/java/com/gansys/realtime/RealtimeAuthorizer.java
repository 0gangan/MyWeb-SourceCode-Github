package com.gansys.realtime;

/**
 * 订阅 / 发送授权 SPI。
 *
 * <p>各业务可以实现这个接口（注册成 Spring bean）来限制自己 namespace 下的
 * destination；默认方法返回 true，保持既有行为。只要有一个授权器返回 false 就拒绝。</p>
 *
 * <p>约定：destination 命名要带业务 namespace（例如 /topic/xq/...、/app/game/...），
 * 授权器只判断自己关心的前缀，其余返回 true。</p>
 */
public interface RealtimeAuthorizer {

    /** 是否允许该登录用户订阅这个 destination。 */
    default boolean canSubscribe(SysPrincipal principal, String destination) {
        return true;
    }

    /** 是否允许该登录用户向这个应用目的地发送消息（destination 以 /app 开头）。 */
    default boolean canSend(SysPrincipal principal, String destination) {
        return true;
    }
}
