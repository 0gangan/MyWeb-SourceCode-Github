package com.awalong.dto;

import lombok.Data;

/**
 * 加入/离开房间入参（用户由会话解析，不再由客户端传 userId）。
 */
@Data
public class RoomJoinRequest {

    private String roomCode;
}
