package com.ganxiangqi.engine;

/**
 * 一步合法走法（引擎内部使用）。captured 为 0 表示目标点为空。
 */
public record XiangqiMove(int fromRow, int fromCol, int toRow, int toCol, char piece, char captured) {
}
