package com.ganxiangqi.model;

import java.time.LocalDateTime;

public record RoomRecord(
        Long id,
        String roomCode,
        Long hostId,
        Long redUserId,
        Long blackUserId,
        int status,
        Long gameId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public static final int STATUS_WAITING = 0;
    public static final int STATUS_PLAYING = 1;
    public static final int STATUS_FINISHED = 2;
}
