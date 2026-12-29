package com.gansys.realtime;

import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Objects;

/**
 * {@link RealtimePublisher} 的默认实现：Spring STOMP 的 SimpMessagingTemplate。
 */
public class SimpRealtimePublisher implements RealtimePublisher {

    private final SimpMessagingTemplate messagingTemplate;

    public SimpRealtimePublisher(SimpMessagingTemplate messagingTemplate) {
        this.messagingTemplate = messagingTemplate;
    }

    @Override
    public void send(String destination, Object payload) {
        Objects.requireNonNull(destination, "destination");
        messagingTemplate.convertAndSend(destination, payload);
    }

    @Override
    public void sendToUser(Long userId, String destination, Object payload) {
        Objects.requireNonNull(userId, "userId");
        Objects.requireNonNull(destination, "destination");
        // SysPrincipal.getName() = userId，与 convertAndSendToUser 的 user 参数对齐
        messagingTemplate.convertAndSendToUser(String.valueOf(userId), destination, payload);
    }
}
