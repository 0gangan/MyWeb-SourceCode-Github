package com.awalong.dto;

import lombok.Data;

import java.util.List;

/**
 * 房间状态视图。
 */
@Data
public class RoomVO {

    private Long roomId;

    private String roomCode;

    private Long hostId;

    /** 0 等待 1 游戏中 2 已结束 */
    private Integer status;

    private Integer playerCount;

    private Integer maxPlayers;

    private List<PlayerVO> players;
}
