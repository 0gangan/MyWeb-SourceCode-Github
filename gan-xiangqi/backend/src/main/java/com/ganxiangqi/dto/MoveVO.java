package com.ganxiangqi.dto;

/**
 * 已落子的棋谱记录。
 */
public record MoveVO(
        int moveNo,
        Long userId,
        String side,
        String piece,
        String captured,
        int fromRow,
        int fromCol,
        int toRow,
        int toCol,
        String notation
) {
}
