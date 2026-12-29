package com.ganxiangqi.model;

import java.time.LocalDateTime;

public record MoveRecord(
        Long id,
        Long gameId,
        int moveNo,
        Long userId,
        String side,
        String piece,
        String captured,
        int fromRow,
        int fromCol,
        int toRow,
        int toCol,
        String notation,
        String fenAfter,
        LocalDateTime createdAt
) {
}
