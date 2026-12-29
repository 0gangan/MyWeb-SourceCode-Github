package com.awalong.dto;

import lombok.Data;

/**
 * 开始对局入参（发起人由会话解析，不再由客户端传 hostId）。
 */
@Data
public class GameStartRequest {

    private Long roomId;
}
