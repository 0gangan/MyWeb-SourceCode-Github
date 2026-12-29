package com.gansys.realtime;

/**
 * 实时消息发布抽象：业务层只依赖这个接口，不直接依赖 SimpMessagingTemplate。
 *
 * <p>以后从单机 SimpleBroker 换成 Redis / MQ / 独立网关时，只需替换实现。</p>
 */
public interface RealtimePublisher {

    /** 广播到某个 destination（如 /topic/xq/game/1）。 */
    void send(String destination, Object payload);

    /** 定向发给某个 sys 用户（按 userId 路由到其所有 STOMP 会话的 /user 队列）。 */
    void sendToUser(Long userId, String destination, Object payload);
}
