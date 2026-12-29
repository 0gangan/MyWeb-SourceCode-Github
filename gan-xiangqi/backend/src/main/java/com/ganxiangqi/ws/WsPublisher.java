package com.ganxiangqi.ws;

import com.gansys.realtime.RealtimePublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 象棋 WebSocket 消息发送封装。
 *
 * <p>底层走共享的 {@link RealtimePublisher}（realtime-core）；destination 命名和消息体属于象棋业务。</p>
 */
@Service
@RequiredArgsConstructor
public class WsPublisher {

    private final RealtimePublisher publisher;

    public void toRoom(String roomCode, GameMessage message) {
        publisher.send("/topic/xq/room/" + roomCode, message);
    }

    public void toGame(Long gameId, GameMessage message) {
        publisher.send("/topic/xq/game/" + gameId, message);
    }
}
