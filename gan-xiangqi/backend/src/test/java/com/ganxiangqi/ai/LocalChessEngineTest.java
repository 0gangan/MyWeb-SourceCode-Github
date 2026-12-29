package com.ganxiangqi.ai;

import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalChessEngineTest {

    private final LocalChessEngine engine = new LocalChessEngine();

    @Test
    void everyLevelReturnsALegalBlackMoveWithinItsBudget() {
        char[][] board = XiangqiEngine.initialBoard();
        List<XiangqiMove> legal = XiangqiEngine.legalMoves(board, Side.BLACK);
        for (AiLevel level : AiLevel.values()) {
            long started = System.nanoTime();
            XiangqiMove move = assertTimeoutPreemptively(Duration.ofSeconds(8),
                    () -> engine.chooseMove(board, Side.BLACK, level).orElseThrow());
            long elapsedMs = (System.nanoTime() - started) / 1_000_000L;
            System.out.printf("本地棋力 %s: %dms，选择 (%d,%d)->(%d,%d)%n", level.getLabel(), elapsedMs,
                    move.fromRow(), move.fromCol(), move.toRow(), move.toCol());
            assertTrue(legal.stream().anyMatch(m -> sameMove(m, move)),
                    "AI 必须从合法着法中选子");
            assertTrue(elapsedMs < level.getThinkBudgetMillis() + 2500,
                    "思考不应远超预算，实际 " + elapsedMs + "ms");
        }
    }

    @Test
    void beginnerTakesTheFreeRookAndDoesNotHangItsOwnKing() {
        char[][] board = XiangqiEngine.parseFen("4k4/9/9/9/9/9/9/r3R4/9/4K4");
        XiangqiMove best = engine.chooseMove(board, Side.BLACK, AiLevel.BEGINNER).orElseThrow();
        assertEquals(7, best.fromRow());
        assertEquals(0, best.fromCol());
        assertEquals(7, best.toRow());
        assertEquals(4, best.toCol(), "吃红车是明显的大子收益，评估函数应识别");
        assertEquals('R', best.captured());
    }

    @Test
    void shallowLevelsSeeTheImmediateRookRecaptureAfterCannonTakesHorse() {
        char[][] board = XiangqiEngine.initialBoard();
        // 入门只有一层、进阶三层，必须依靠静态搜索看到红车立即吃回黑炮。
        // 高手会继续计算弃子后对红兵的攻势，属于更深一层的战术判断，不在此断言范围内。
        for (AiLevel level : new AiLevel[]{AiLevel.BEGINNER, AiLevel.INTERMEDIATE}) {
            XiangqiMove move = engine.chooseMove(board, Side.BLACK, level).orElseThrow();
            boolean hangsCannon = move.fromRow() == 2 && move.fromCol() == 1
                    && move.toRow() == 9 && move.toCol() == 1;
            assertFalse(hangsCannon,
                    level.getLabel() + "不应只看眼前吃马而忽略红车立即吃回：静态搜索必须看穿吃子交换");
        }
    }

    @Test
    void evaluationIsSymmetricAndMaterialAware() {
        char[][] initial = XiangqiEngine.initialBoard();
        assertEquals(0, engine.evaluate(initial, Side.RED));
        assertEquals(0, engine.evaluate(initial, Side.BLACK));

        char[][] redUpRook = XiangqiEngine.parseFen("4k4/9/9/9/9/9/9/9/9/3RK4");
        assertTrue(engine.evaluate(redUpRook, Side.RED) > 500);
        assertTrue(engine.evaluate(redUpRook, Side.BLACK) < -500);
    }

    @Test
    void noLegalMoveReturnsEmptyInsteadOfInventingOne() {
        // 黑将无路可走且未被将军（困毙）：仅用于确认空着法列表时安全返回 Optional.empty。
        char[][] board = XiangqiEngine.parseFen("4k4/3R1R3/9/9/9/4P4/9/9/9/4K4");
        assertFalse(engine.chooseMove(board, Side.BLACK, AiLevel.MASTER).isPresent());
    }

    private static boolean sameMove(XiangqiMove a, XiangqiMove b) {
        return a.fromRow() == b.fromRow() && a.fromCol() == b.fromCol()
                && a.toRow() == b.toRow() && a.toCol() == b.toCol();
    }
}
