package com.gansys.realtime;

import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;

import java.security.Principal;
import java.util.List;

/**
 * 客户端入站 STOMP 帧的公共守卫：
 * <ul>
 *   <li>SUBSCRIBE / SEND 必须带统一的 {@link SysPrincipal}（握手已经验过 JWT）；</li>
 *   <li>SEND 只允许发到应用前缀（默认 /app/...），禁止客户端直接 SEND 到 /topic 广播；</li>
 *   <li>再交给各业务注册的 {@link RealtimeAuthorizer} 做频道级授权。</li>
 * </ul>
 */
public class RealtimeAuthorizationInterceptor implements ChannelInterceptor {

    private final List<RealtimeAuthorizer> authorizers;
    private final String applicationPrefix;

    public RealtimeAuthorizationInterceptor(List<RealtimeAuthorizer> authorizers, String applicationPrefix) {
        this.authorizers = List.copyOf(authorizers);
        String prefix = (applicationPrefix == null || applicationPrefix.isBlank()) ? "/app" : applicationPrefix;
        this.applicationPrefix = prefix.endsWith("/") ? prefix.substring(0, prefix.length() - 1) : prefix;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null) {
            return message;
        }
        StompCommand command = accessor.getCommand();
        if (command != StompCommand.SUBSCRIBE && command != StompCommand.SEND) {
            return message;
        }
        Principal user = accessor.getUser();
        if (!(user instanceof SysPrincipal principal)) {
            throw new MessagingException("WebSocket 未登录");
        }
        String destination = accessor.getDestination();
        if (destination == null || destination.isBlank()) {
            throw new MessagingException("缺少 destination");
        }
        if (command == StompCommand.SEND) {
            if (!destination.equals(applicationPrefix) && !destination.startsWith(applicationPrefix + "/")) {
                throw new MessagingException("客户端只能向应用目的地（" + applicationPrefix + "/...）发送消息");
            }
            boolean allowed = authorizers.stream().allMatch(a -> a.canSend(principal, destination));
            if (!allowed) {
                throw new MessagingException("无权向该频道发送消息: " + destination);
            }
        } else {
            boolean allowed = authorizers.stream().allMatch(a -> a.canSubscribe(principal, destination));
            if (!allowed) {
                throw new MessagingException("无权订阅该频道: " + destination);
            }
        }
        return message;
    }
}
