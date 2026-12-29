package com.awalong.ws.message;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 出站消息通用封装。data 为具体业务载荷。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class GameMessage {

    private String type;

    private Long gameId;

    private String roomCode;

    private Object data;
}
