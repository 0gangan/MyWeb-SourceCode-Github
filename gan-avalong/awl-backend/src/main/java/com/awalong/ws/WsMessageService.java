package com.awalong.ws;

import com.awalong.ws.message.GameMessage;
import com.gansys.realtime.RealtimePublisher;
import org.springframework.stereotype.Service;

/**
 * 阿瓦隆 WebSocket 消息发送封装。
 *
 * <p>底层走共享的 {@link RealtimePublisher}（realtime-core）；destination 命名和消息体属于阿瓦隆业务。</p>
 */
@Service
public class WsMessageService {

    private final RealtimePublisher publisher;

    public WsMessageService(RealtimePublisher publisher) {
        this.publisher = publisher;
    }

    /** 房间广播 */
    public void sendToRoom(String roomCode, GameMessage message) {
        publisher.send("/topic/room/" + roomCode, message);
    }

    /** 对局广播 */
    public void sendToGame(Long gameId, GameMessage message) {
        publisher.send("/topic/game/" + gameId, message);
    }

    /** 定向私聊（夜间身份等，仅目标用户可见） */
    public void sendToUser(Long userId, GameMessage message) {
        publisher.sendToUser(userId, "/queue/private", message);
    }
}
