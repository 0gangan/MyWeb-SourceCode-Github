package com.awalong.dto;

import lombok.Data;

/**
 * 创建房间入参（房主由会话解析，不再由客户端传 userId）。
 */
@Data
public class RoomCreateRequest {

    /** 最大人数（5~10），缺省 10 */
    private Integer maxPlayers;
}
