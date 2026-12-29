package com.ganxiangqi.engine;

import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 生成中文棋谱记法，例如：炮二平五、马8进7、前兵进一。
 *
 * <p>红方使用中文数字、黑方使用阿拉伯数字；同列同种棋子按“前/后”区分。</p>
 */
@UtilityClass
public class XiangqiNotation {

    private static final String[] RED_NUMBERS = {"", "一", "二", "三", "四", "五", "六", "七", "八", "九"};

    public static String describe(char[][] board, XiangqiMove move) {
        char piece = move.piece();
        Side side = Side.ofPiece(piece);
        String name = pieceName(piece);
        String originFile = fileLabel(side, move.fromCol());
        String destFile = fileLabel(side, move.toCol());

        // 同列同兵种（车/马/炮/兵等）时，用前/后替代起点路数
        List<Integer> sameFileRows = new ArrayList<>();
        for (int r = 0; r < XiangqiEngine.ROWS; r++) {
            if (board[r][move.fromCol()] == piece) {
                sameFileRows.add(r);
            }
        }
        String prefix;
        if (sameFileRows.size() > 1) {
            // 靠近对方底线的是“前”
            sameFileRows.sort(Comparator.naturalOrder());
            if (side == Side.BLACK) {
                Collections.reverse(sameFileRows);
            }
            int index = sameFileRows.indexOf(move.fromRow());
            prefix = positionPrefix(index, sameFileRows.size(), side) + name;
        } else {
            prefix = name + originFile;
        }

        if (move.fromRow() == move.toRow()) {
            return prefix + "平" + destFile;
        }
        boolean forward = side == Side.RED
                ? move.toRow() < move.fromRow()
                : move.toRow() > move.fromRow();
        String direction = forward ? "进" : "退";
        char upper = Character.toUpperCase(piece);
        if (upper == 'R' || upper == 'C' || upper == 'K' || upper == 'P') {
            int distance = Math.abs(move.toRow() - move.fromRow());
            return prefix + direction + numberLabel(side, distance);
        }
        // 马/相(象)/仕(士) 记目标路数
        return prefix + direction + destFile;
    }

    private static String positionPrefix(int index, int count, Side side) {
        if (index == 0) {
            return "前";
        }
        if (index == count - 1) {
            return "后";
        }
        if (count == 3) {
            return "中";
        }
        return numberLabel(side, index + 1);
    }

    private static String fileLabel(Side side, int col) {
        int number = side == Side.RED ? 9 - col : col + 1;
        return numberLabel(side, number);
    }

    private static String numberLabel(Side side, int number) {
        if (side == Side.RED) {
            return number >= 1 && number <= 9 ? RED_NUMBERS[number] : String.valueOf(number);
        }
        return String.valueOf(number);
    }

    private static String pieceName(char piece) {
        return switch (piece) {
            case 'K' -> "帅";
            case 'A' -> "仕";
            case 'B' -> "相";
            case 'N' -> "马";
            case 'R' -> "車";
            case 'C' -> "炮";
            case 'P' -> "兵";
            case 'k' -> "将";
            case 'a' -> "士";
            case 'b' -> "象";
            case 'n' -> "马";
            case 'r' -> "車";
            case 'c' -> "炮";
            case 'p' -> "卒";
            default -> "?";
        };
    }
}
