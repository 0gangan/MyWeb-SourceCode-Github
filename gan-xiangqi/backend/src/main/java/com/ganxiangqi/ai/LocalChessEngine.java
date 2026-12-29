package com.ganxiangqi.ai;

import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * 不依赖外部服务的象棋棋力引擎：迭代加深 + Alpha-Beta + 子力/位置评估。
 *
 * <p>它是 AI 棋手的本地兜底，也是没有配置大模型密钥时立刻可用的对手。
 * 所有最终着法都来自 {@link XiangqiEngine#legalMoves}，AI 永远不会走非法棋。</p>
 */
@Component
public class LocalChessEngine {

    private static final int INF = 1_000_000;
    private static final int MATE = 500_000;
    private static final int KING_VALUE = 100_000;

    public Optional<XiangqiMove> chooseMove(char[][] board, Side side, AiLevel level) {
        List<XiangqiMove> rootMoves = new ArrayList<>(XiangqiEngine.legalMoves(board, side));
        if (rootMoves.isEmpty()) {
            return Optional.empty();
        }
        AiLevel effective = level == null ? AiLevel.DEFAULT : level;
        rootMoves.sort((a, b) -> Integer.compare(movePriority(board, b), movePriority(board, a)));
        XiangqiMove best = rootMoves.get(0);
        if (rootMoves.size() == 1) {
            return Optional.of(best);
        }

        SearchState state = new SearchState(System.nanoTime()
                + TimeUnit.MILLISECONDS.toNanos(Math.max(1L, effective.getThinkBudgetMillis())));
        int[] scores = new int[rootMoves.size()];
        List<Integer> order = new ArrayList<>(rootMoves.size());
        for (int i = 0; i < rootMoves.size(); i++) {
            order.add(i);
        }

        for (int depth = 1; depth <= effective.getSearchDepth(); depth++) {
            int alpha = -INF;
            int iterationBest = -1;
            int iterationBestScore = -INF;
            try {
                for (int idx : order) {
                    if (state.expired()) {
                        throw Timeout.INSTANCE;
                    }
                    XiangqiMove candidate = rootMoves.get(idx);
                    char[][] next = XiangqiEngine.applyMove(board, candidate);
                    int score = -negamax(next, side.opposite(), depth - 1, -INF, -alpha, 1, state);
                    scores[idx] = score;
                    if (score > iterationBestScore) {
                        iterationBestScore = score;
                        iterationBest = idx;
                    }
                    if (score > alpha) {
                        alpha = score;
                    }
                }
            } catch (Timeout ignored) {
                // 未完成的一层不采用，返回上一层（或启发式首选）已经验证的结果。
                break;
            }
            best = rootMoves.get(iterationBest);
            order.sort(Comparator.comparingInt((Integer i) -> scores[i]).reversed());
            if (Math.abs(iterationBestScore) >= MATE - 1000) {
                // 已找到强制将死（或被将死的最优拖延），无需继续加深。
                break;
            }
        }
        return Optional.of(best);
    }

    private int negamax(char[][] board, Side side, int depth, int alpha, int beta,
                        int ply, SearchState state) {
        state.visit();
        if ((state.nodes & 31L) == 0L && state.expired()) {
            throw Timeout.INSTANCE;
        }
        if (depth <= 0) {
            return quiescence(board, side, alpha, beta, ply, state);
        }
        List<XiangqiMove> moves = new ArrayList<>(XiangqiEngine.legalMoves(board, side));
        if (moves.isEmpty()) {
            // 轮到走棋的一方无子可走：被将死或困毙，均判负。
            return -MATE + ply;
        }
        moves.sort((a, b) -> Integer.compare(movePriority(board, b), movePriority(board, a)));
        int best = -INF;
        for (XiangqiMove move : moves) {
            char[][] next = XiangqiEngine.applyMove(board, move);
            int score = -negamax(next, side.opposite(), depth - 1, -beta, -alpha, ply + 1, state);
            if (score > best) {
                best = score;
            }
            if (best > alpha) {
                alpha = best;
            }
            if (alpha >= beta) {
                break;
            }
        }
        return best;
    }

    /**
     * 静态搜索（吃子延伸）：只把尖锐的吃子交换算完，避免普通搜索在“刚吃完、还没被吃回”的叶子上误判。
     * 被将军时必须搜索全部应将着法，不能使用 stand-pat 静估；无子可走仍然是被将死或困毙。
     */
    private int quiescence(char[][] board, Side side, int alpha, int beta, int ply, SearchState state) {
        state.visit();
        if ((state.nodes & 31L) == 0L && state.expired()) {
            throw Timeout.INSTANCE;
        }
        List<XiangqiMove> legal = new ArrayList<>(XiangqiEngine.legalMoves(board, side));
        if (legal.isEmpty()) {
            return -MATE + ply;
        }
        boolean inCheck = XiangqiEngine.isInCheck(board, side);
        int best;
        if (inCheck) {
            best = -INF;
        } else {
            best = evaluate(board, side);
            if (best >= beta) {
                return best;
            }
            if (best > alpha) {
                alpha = best;
            }
            legal.removeIf(move -> move.captured() == 0);
        }
        legal.sort((a, b) -> Integer.compare(movePriority(board, b), movePriority(board, a)));
        for (XiangqiMove move : legal) {
            char[][] next = XiangqiEngine.applyMove(board, move);
            int score = -quiescence(next, side.opposite(), -beta, -alpha, ply + 1, state);
            if (score > best) {
                best = score;
            }
            if (best > alpha) {
                alpha = best;
            }
            if (alpha >= beta) {
                break;
            }
        }
        return best;
    }

    /** 从当前行棋方视角评估局面（红方为正，黑方取负）。 */
    int evaluate(char[][] board, Side side) {
        int red = 0;
        int black = 0;
        for (int r = 0; r < XiangqiEngine.ROWS; r++) {
            for (int c = 0; c < XiangqiEngine.COLS; c++) {
                char piece = board[r][c];
                if (piece == 0) {
                    continue;
                }
                boolean isRed = Character.isUpperCase(piece);
                int value = pieceValue(piece) + positionBonus(piece, r, c, isRed);
                if (isRed) {
                    red += value;
                } else {
                    black += value;
                }
            }
        }
        int redPerspective = red - black;
        return side == Side.RED ? redPerspective : -redPerspective;
    }

    private static int positionBonus(char piece, int r, int c, boolean red) {
        char type = Character.toUpperCase(piece);
        int center = 4 - Math.abs(c - 4);
        return switch (type) {
            case 'P' -> {
                // 过河兵/卒更有价值，越靠近对方九宫越危险；中兵略优。
                int advance = red ? 6 - r : r - 3;
                int crossed = red ? (r <= 4 ? 1 : 0) : (r >= 5 ? 1 : 0);
                yield Math.max(0, advance) * (crossed == 1 ? 18 : 6)
                        + (crossed == 1 ? 15 + center * 6 : center * 2);
            }
            case 'N', 'C' -> {
                int advance = red ? Math.max(0, 9 - r) : Math.max(0, r);
                yield center * 5 + advance * 2;
            }
            case 'R' -> center * 2;
            default -> 0;
        };
    }

    private static int movePriority(char[][] board, XiangqiMove move) {
        int captured = move.captured() == 0 ? 0 : pieceValue(move.captured());
        int attacker = pieceValue(move.piece());
        int score = captured > 0 ? 50_000 + captured * 16 - attacker / 8 : 0;
        int tr = move.toRow();
        int tc = move.toCol();
        char type = Character.toUpperCase(move.piece());
        if (type == 'P' || type == 'N' || type == 'C' || type == 'R') {
            score += positionBonus(move.piece(), tr, tc, Character.isUpperCase(move.piece()));
        }
        return score;
    }

    private static int pieceValue(char piece) {
        return switch (Character.toUpperCase(piece)) {
            case 'K' -> KING_VALUE;
            case 'R' -> 900;
            case 'C' -> 450;
            case 'N' -> 400;
            case 'A' -> 200;
            case 'B' -> 200;
            case 'P' -> 100;
            default -> 0;
        };
    }

    private static final class SearchState {
        private final long deadlineNanos;
        private long nodes;

        private SearchState(long deadlineNanos) {
            this.deadlineNanos = deadlineNanos;
        }

        private void visit() {
            nodes++;
        }

        private boolean expired() {
            return System.nanoTime() >= deadlineNanos;
        }
    }

    /** 无堆栈的可控超时，不携带任何日志噪音。 */
    private static final class Timeout extends RuntimeException {
        private static final Timeout INSTANCE = new Timeout();

        private Timeout() {
            super(null, null, false, false);
        }
    }
}
