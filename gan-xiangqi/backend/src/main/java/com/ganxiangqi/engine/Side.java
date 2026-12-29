package com.ganxiangqi.engine;

/**
 * 中国象棋阵营：红方（棋盘下方）与黑方（棋盘上方）。
 */
public enum Side {
    RED,
    BLACK;

    public Side opposite() {
        return this == RED ? BLACK : RED;
    }

    /** 根据棋子字符判断所属阵营；空位返回 null。大写为红方，小写为黑方。 */
    public static Side ofPiece(char piece) {
        if (piece == 0) {
            return null;
        }
        return Character.isUpperCase(piece) ? RED : BLACK;
    }
}
