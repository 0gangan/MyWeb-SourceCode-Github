package com.ganxiangqi.dto;

/**
 * 当前行棋方的合法走法（供前端高亮与落子提示）。
 */
public record LegalMoveVO(
        int fromRow,
        int fromCol,
        int toRow,
        int toCol,
        String piece,
        String captured
) {
}
