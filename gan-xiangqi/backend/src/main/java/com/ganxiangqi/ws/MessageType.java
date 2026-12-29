package com.ganxiangqi.ws;

import lombok.experimental.UtilityClass;

/**
 * WebSocket 广播消息类型。
 */
@UtilityClass
public class MessageType {

    /** 房间广播：加入/离开/开始/结束 */
    public static final String ROOM_UPDATE = "ROOM_UPDATE";

    /** 对局广播：落子/认输后的完整局面 */
    public static final String GAME_UPDATE = "GAME_UPDATE";
}
