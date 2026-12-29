package com.ganxiangqi.engine;

import lombok.experimental.UtilityClass;

import java.util.ArrayList;
import java.util.List;

/**
 * 中国象棋规则引擎（纯函数、无状态、后端权威）。
 *
 * <p>坐标约定：棋盘 10 行 × 9 列，row=0 是黑方底线，row=9 是红方底线；
 * 大写字母为红方：K 帅、A 仕、B 相、N 马、R 车、C 炮、P 兵；
 * 小写字母为黑方：k 将、a 士、b 象、n 马、r 车、c 炮、p 卒；空位用 0 表示。</p>
 */
@UtilityClass
public class XiangqiEngine {

    public static final int ROWS = 10;
    public static final int COLS = 9;

    /** 初始局面（无回合字段的棋盘 FEN，红方先行）。 */
    public static final String INITIAL_FEN = "rnbakabnr/9/1c5c1/p1p1p1p1p/9/9/P1P1P1P1P/1C5C1/9/RNBAKABNR";

    /** 六十回合（120 个半回合）内没有吃子，自动判和。 */
    public static final int DRAW_NO_CAPTURE_PLIES = 120;

    public static char[][] initialBoard() {
        return parseFen(INITIAL_FEN);
    }

    /** 解析 10 段棋盘 FEN（rank 0 为黑方底线）。 */
    public static char[][] parseFen(String fen) {
        if (fen == null) {
            throw new IllegalArgumentException("FEN 不能为空");
        }
        String[] ranks = fen.trim().split("/");
        if (ranks.length != ROWS) {
            throw new IllegalArgumentException("棋盘 FEN 必须有 10 行");
        }
        char[][] board = new char[ROWS][COLS];
        for (int r = 0; r < ROWS; r++) {
            int c = 0;
            for (char ch : ranks[r].toCharArray()) {
                if (ch >= '1' && ch <= '9') {
                    c += ch - '0';
                } else {
                    if (c >= COLS) {
                        throw new IllegalArgumentException("棋盘 FEN 列数超出 9 列: " + ranks[r]);
                    }
                    board[r][c++] = ch == '.' ? 0 : ch;
                }
            }
            if (c != COLS) {
                throw new IllegalArgumentException("棋盘 FEN 第 " + (r + 1) + " 行不是 9 列: " + ranks[r]);
            }
        }
        return board;
    }

    public static String toFen(char[][] board) {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < ROWS; r++) {
            if (r > 0) {
                sb.append('/');
            }
            int empty = 0;
            for (int c = 0; c < COLS; c++) {
                char p = board[r][c];
                if (p == 0) {
                    empty++;
                } else {
                    if (empty > 0) {
                        sb.append(empty);
                        empty = 0;
                    }
                    sb.append(p);
                }
            }
            if (empty > 0) {
                sb.append(empty);
            }
        }
        return sb.toString();
    }

    public static char[][] copy(char[][] board) {
        char[][] copy = new char[ROWS][COLS];
        for (int r = 0; r < ROWS; r++) {
            System.arraycopy(board[r], 0, copy[r], 0, COLS);
        }
        return copy;
    }

    /** 生成某方全部合法走法（已过滤送将、将帅照面等非法走法）。 */
    public static List<XiangqiMove> legalMoves(char[][] board, Side side) {
        List<XiangqiMove> legal = new ArrayList<>();
        if (side == null) {
            return legal;
        }
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                char piece = board[r][c];
                if (piece == 0 || Side.ofPiece(piece) != side) {
                    continue;
                }
                for (int[] target : pseudoTargets(board, r, c, side)) {
                    int tr = target[0];
                    int tc = target[1];
                    char captured = board[tr][tc];
                    char[][] next = copy(board);
                    next[r][c] = 0;
                    next[tr][tc] = piece;
                    if (!isInCheck(next, side)) {
                        legal.add(new XiangqiMove(r, c, tr, tc, piece, captured));
                    }
                }
            }
        }
        return legal;
    }

    /** 某方是否正被将军（包含将帅照面、马腿/象眼/炮架等全部攻击方式）。 */
    public static boolean isInCheck(char[][] board, Side side) {
        if (side == null) {
            return false;
        }
        char king = side == Side.RED ? 'K' : 'k';
        int kr = -1;
        int kc = -1;
        for (int r = 0; r < ROWS && kr < 0; r++) {
            for (int c = 0; c < COLS; c++) {
                if (board[r][c] == king) {
                    kr = r;
                    kc = c;
                    break;
                }
            }
        }
        if (kr < 0) {
            return false;
        }
        Side opponent = side.opposite();
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                char piece = board[r][c];
                if (piece == 0 || Side.ofPiece(piece) != opponent) {
                    continue;
                }
                for (int[] target : pseudoTargets(board, r, c, opponent)) {
                    if (target[0] == kr && target[1] == kc) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 执行一步已经在 legalMoves 中确认过的走法，返回新棋盘（不修改入参）。 */
    public static char[][] applyMove(char[][] board, XiangqiMove move) {
        char[][] next = copy(board);
        next[move.toRow()][move.toCol()] = next[move.fromRow()][move.fromCol()];
        next[move.fromRow()][move.fromCol()] = 0;
        return next;
    }

    // ==================== 棋子伪合法走法（未过滤送将） ====================

    private static List<int[]> pseudoTargets(char[][] board, int r, int c, Side side) {
        List<int[]> targets = new ArrayList<>();
        char piece = board[r][c];
        switch (Character.toUpperCase(piece)) {
            case 'K' -> generalTargets(board, r, c, side, targets);
            case 'A' -> advisorTargets(board, r, c, side, targets);
            case 'B' -> elephantTargets(board, r, c, side, targets);
            case 'N' -> horseTargets(board, r, c, side, targets);
            case 'R' -> rookTargets(board, r, c, side, targets);
            case 'C' -> cannonTargets(board, r, c, side, targets);
            case 'P' -> pawnTargets(board, r, c, side, targets);
            default -> {
                // 未知字符不产生走法
            }
        }
        return targets;
    }

    private static void generalTargets(char[][] board, int r, int c, Side side, List<int[]> targets) {
        int[][] steps = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] step : steps) {
            int tr = r + step[0];
            int tc = c + step[1];
            if (inPalace(tr, tc, side)) {
                addIfAvailable(board, side, tr, tc, targets);
            }
        }
        // 将帅照面：同列中间无子时，帅/将可以沿直线“吃”对方将帅（也用于攻击判定）
        char enemyKing = side == Side.RED ? 'k' : 'K';
        int dr = side == Side.RED ? -1 : 1;
        for (int rr = r + dr; rr >= 0 && rr < ROWS; rr += dr) {
            char q = board[rr][c];
            if (q == 0) {
                continue;
            }
            if (q == enemyKing) {
                targets.add(new int[]{rr, c});
            }
            break;
        }
    }

    private static void advisorTargets(char[][] board, int r, int c, Side side, List<int[]> targets) {
        int[][] steps = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};
        for (int[] step : steps) {
            int tr = r + step[0];
            int tc = c + step[1];
            if (inPalace(tr, tc, side)) {
                addIfAvailable(board, side, tr, tc, targets);
            }
        }
    }

    private static void elephantTargets(char[][] board, int r, int c, Side side, List<int[]> targets) {
        int[][] steps = {{-2, -2}, {-2, 2}, {2, -2}, {2, 2}};
        for (int[] step : steps) {
            int tr = r + step[0];
            int tc = c + step[1];
            if (!inside(tr, tc)) {
                continue;
            }
            // 相/象不能过河：红相只能在 row 5~9，黑象只能在 row 0~4
            if (side == Side.RED ? tr < 5 : tr > 4) {
                continue;
            }
            // 塞象眼
            if (board[r + step[0] / 2][c + step[1] / 2] != 0) {
                continue;
            }
            addIfAvailable(board, side, tr, tc, targets);
        }
    }

    private static void horseTargets(char[][] board, int r, int c, Side side, List<int[]> targets) {
        int[][] steps = {{-2, -1}, {-2, 1}, {-1, -2}, {-1, 2},
                {1, -2}, {1, 2}, {2, -1}, {2, 1}};
        for (int[] step : steps) {
            int tr = r + step[0];
            int tc = c + step[1];
            if (!inside(tr, tc)) {
                continue;
            }
            // 蹩马腿：沿移动 2 格的方向检查相邻格
            int legR = r + (Math.abs(step[0]) == 2 ? step[0] / 2 : 0);
            int legC = c + (Math.abs(step[1]) == 2 ? step[1] / 2 : 0);
            if (board[legR][legC] != 0) {
                continue;
            }
            addIfAvailable(board, side, tr, tc, targets);
        }
    }

    private static void rookTargets(char[][] board, int r, int c, Side side, List<int[]> targets) {
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] dir : dirs) {
            int tr = r + dir[0];
            int tc = c + dir[1];
            while (inside(tr, tc)) {
                char q = board[tr][tc];
                if (q == 0) {
                    targets.add(new int[]{tr, tc});
                } else {
                    if (Side.ofPiece(q) != side) {
                        targets.add(new int[]{tr, tc});
                    }
                    break;
                }
                tr += dir[0];
                tc += dir[1];
            }
        }
    }

    private static void cannonTargets(char[][] board, int r, int c, Side side, List<int[]> targets) {
        int[][] dirs = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        for (int[] dir : dirs) {
            int tr = r + dir[0];
            int tc = c + dir[1];
            boolean hasScreen = false;
            while (inside(tr, tc)) {
                char q = board[tr][tc];
                if (!hasScreen) {
                    if (q == 0) {
                        targets.add(new int[]{tr, tc});
                    } else {
                        // 找到炮架：不能吃它，继续越过它找后面的目标
                        hasScreen = true;
                    }
                } else if (q != 0) {
                    // 隔一个炮架后，第一个棋子若为对方即可吃
                    if (Side.ofPiece(q) != side) {
                        targets.add(new int[]{tr, tc});
                    }
                    break;
                }
                tr += dir[0];
                tc += dir[1];
            }
        }
    }

    private static void pawnTargets(char[][] board, int r, int c, Side side, List<int[]> targets) {
        int forward = side == Side.RED ? -1 : 1;
        addIfAvailable(board, side, r + forward, c, targets);
        boolean crossedRiver = side == Side.RED ? r <= 4 : r >= 5;
        if (crossedRiver) {
            addIfAvailable(board, side, r, c - 1, targets);
            addIfAvailable(board, side, r, c + 1, targets);
        }
    }

    private static void addIfAvailable(char[][] board, Side side, int r, int c, List<int[]> targets) {
        if (!inside(r, c)) {
            return;
        }
        char q = board[r][c];
        if (q == 0 || Side.ofPiece(q) != side) {
            targets.add(new int[]{r, c});
        }
    }

    private static boolean inside(int r, int c) {
        return r >= 0 && r < ROWS && c >= 0 && c < COLS;
    }

    /** 九宫：红方 row 7~9、黑方 row 0~2，col 3~5。 */
    private static boolean inPalace(int r, int c, Side side) {
        if (c < 3 || c > 5) {
            return false;
        }
        return side == Side.RED ? r >= 7 && r <= 9 : r >= 0 && r <= 2;
    }
}
