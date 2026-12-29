package com.ganxiangqi.model;

import java.time.LocalDateTime;

public record GameRecord(
        Long id,
        Long roomId,
        Long redUserId,
        Long blackUserId,
        String boardFen,
        String sideToMove,
        String status,
        String resultReason,
        Long winnerUserId,
        int moveCount,
        int noCapturePlies,
        Integer lastFromRow,
        Integer lastFromCol,
        Integer lastToRow,
        Integer lastToCol,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        LocalDateTime endedAt,
        Long undoRequestUserId
) {
    public static final String STATUS_PLAYING = "PLAYING";
    public static final String STATUS_RED_WIN = "RED_WIN";
    public static final String STATUS_BLACK_WIN = "BLACK_WIN";
    public static final String STATUS_DRAW = "DRAW";
}
