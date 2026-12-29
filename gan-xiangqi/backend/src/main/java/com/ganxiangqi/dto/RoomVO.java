package com.ganxiangqi.dto;

import java.util.List;

/**
 * 房间状态视图。seat=0 红方、seat=1 黑方。
 */
public record RoomVO(
        Long roomId,
        String roomCode,
        Long hostId,
        int status,
        int playerCount,
        int maxPlayers,
        Long gameId,
        List<RoomPlayerVO> players
) {
}
