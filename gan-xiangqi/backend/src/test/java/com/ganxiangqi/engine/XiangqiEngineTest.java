package com.ganxiangqi.engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class XiangqiEngineTest {

    @Test
    void initialPositionHas44MovesAndFenRoundTrips() {
        char[][] board = XiangqiEngine.initialBoard();
        List<XiangqiMove> moves = XiangqiEngine.legalMoves(board, Side.RED);
        assertEquals(44, moves.size(), "初始红方 44 步（含两门炮隔炮打马）");
        assertEquals(XiangqiEngine.INITIAL_FEN, XiangqiEngine.toFen(board));
        assertEquals('k', board[0][4]);
        assertEquals('K', board[9][4]);
        assertFalse(XiangqiEngine.isInCheck(board, Side.RED));
        assertFalse(XiangqiEngine.isInCheck(board, Side.BLACK));
    }

    @Test
    void rejectsMalformedFen() {
        assertThrows(IllegalArgumentException.class, () -> XiangqiEngine.parseFen("9/9/9"));
        assertThrows(IllegalArgumentException.class, () -> XiangqiEngine.parseFen("99/9/9/9/9/9/9/9/9/9"));
        assertThrows(IllegalArgumentException.class, () -> XiangqiEngine.parseFen(null));
    }

    @Test
    void horseLegBlocksTwoTargets() {
        char[][] board = boardWithKings(0, 3);
        put(board, 4, 4, 'N');
        put(board, 3, 4, 'P'); // 蹩住向上的马腿
        List<int[]> targets = targetsFrom(XiangqiEngine.legalMoves(board, Side.RED), 4, 4);
        assertFalse(contains(targets, 2, 3));
        assertFalse(contains(targets, 2, 5));
        assertTrue(contains(targets, 6, 3));
        assertTrue(contains(targets, 6, 5));
        assertTrue(contains(targets, 3, 2));
        assertTrue(contains(targets, 3, 6));
    }

    @Test
    void elephantCannotCrossRiverAndEyeCanBeBlocked() {
        char[][] board = boardWithKings(0, 3);
        put(board, 5, 2, 'B');
        put(board, 6, 3, 'P'); // 塞住 (5,2)->(7,4) 的象眼
        List<int[]> targets = targetsFrom(XiangqiEngine.legalMoves(board, Side.RED), 5, 2);
        assertFalse(contains(targets, 3, 0), "红相不能过河");
        assertFalse(contains(targets, 3, 4), "红相不能过河");
        assertTrue(contains(targets, 7, 0));
        assertFalse(contains(targets, 7, 4), "象眼被塞");
    }

    @Test
    void advisorAndGeneralStayInsidePalace() {
        char[][] board = boardWithKings(0, 3);
        put(board, 7, 3, 'A');
        put(board, 2, 3, 'a');
        List<int[]> advisor = targetsFrom(XiangqiEngine.legalMoves(board, Side.RED), 7, 3);
        assertEquals(1, advisor.size());
        assertTrue(contains(advisor, 8, 4));
        assertFalse(contains(advisor, 8, 2));
        assertFalse(contains(advisor, 6, 4));

        List<int[]> general = targetsFrom(XiangqiEngine.legalMoves(board, Side.RED), 9, 4);
        assertTrue(contains(general, 8, 4));
        assertTrue(contains(general, 9, 3));
        assertTrue(contains(general, 9, 5));
        assertTrue(general.stream().allMatch(p -> p[1] >= 3 && p[1] <= 5 && p[0] >= 7));

        char[][] corner = boardWithKings(0, 5);
        put(corner, 9, 4, '\0');
        put(corner, 9, 3, 'K');
        List<int[]> cornerMoves = targetsFrom(XiangqiEngine.legalMoves(corner, Side.RED), 9, 3);
        assertTrue(contains(cornerMoves, 9, 4));
        assertTrue(contains(cornerMoves, 8, 3));
        assertFalse(contains(cornerMoves, 9, 2));
        assertFalse(contains(cornerMoves, 8, 2));

        List<int[]> blackAdvisor = targetsFrom(XiangqiEngine.legalMoves(board, Side.BLACK), 2, 3);
        assertTrue(contains(blackAdvisor, 1, 4));
        assertFalse(contains(blackAdvisor, 3, 4));
    }

    @Test
    void cannonNeedsExactlyOneScreenToCapture() {
        char[][] board = boardWithKings(0, 3);
        put(board, 5, 2, 'C');
        put(board, 5, 3, 'P');
        put(board, 5, 4, 'p');
        put(board, 5, 6, 'p');
        List<int[]> targets = targetsFrom(XiangqiEngine.legalMoves(board, Side.RED), 5, 2);
        assertTrue(contains(targets, 5, 4), "隔一个炮架可以吃子");
        assertFalse(contains(targets, 5, 5), "越过炮架后不能落在空位");
        assertFalse(contains(targets, 5, 6), "只能吃炮架后的第一个棋子");
        assertFalse(contains(targets, 5, 3), "不能吃己方炮架");
        assertTrue(contains(targets, 4, 2));
        assertTrue(contains(targets, 5, 1));
        assertTrue(contains(targets, 5, 0));
    }

    @Test
    void cannonCannotCaptureWithoutScreen() {
        char[][] board = boardWithKings(0, 3);
        put(board, 5, 2, 'C');
        put(board, 5, 4, 'p');
        List<int[]> targets = targetsFrom(XiangqiEngine.legalMoves(board, Side.RED), 5, 2);
        assertFalse(contains(targets, 5, 4), "没有炮架不能吃子");
        assertTrue(contains(targets, 5, 3));
        assertFalse(contains(targets, 5, 5));
    }

    @Test
    void flyingGeneralBlocksExposingMovesAndDetectsFacing() {
        char[][] board = boardWithKings(0, 4);
        put(board, 5, 4, 'R');
        List<XiangqiMove> moves = XiangqiEngine.legalMoves(board, Side.RED);
        List<int[]> rookTargets = targetsFrom(moves, 5, 4);
        assertFalse(contains(rookTargets, 5, 3), "横移会露出将帅照面");
        assertFalse(contains(rookTargets, 5, 5));
        assertTrue(contains(rookTargets, 4, 4));

        char[][] facing = boardWithKings(0, 4);
        assertTrue(XiangqiEngine.isInCheck(facing, Side.RED));
        assertTrue(XiangqiEngine.isInCheck(facing, Side.BLACK));
        assertTrue(XiangqiEngine.legalMoves(facing, Side.RED).stream()
                .noneMatch(m -> m.piece() == 'K' && m.toRow() == 8 && m.toCol() == 4),
                "帅不能走到仍与将照面的位置");
    }

    @Test
    void checkmatePositionHasNoLegalReply() {
        char[][] board = XiangqiEngine.parseFen("4k4/8R/2N3N2/3N5/9/4P4/9/9/9/4K4");
        XiangqiMove mate = XiangqiEngine.legalMoves(board, Side.RED).stream()
                .filter(m -> m.fromRow() == 1 && m.fromCol() == 8 && m.toRow() == 1 && m.toCol() == 4)
                .findFirst().orElse(null);
        assertNotNull(mate, "车沉底到 (1,4) 应将");
        char[][] after = XiangqiEngine.applyMove(board, mate);
        assertTrue(XiangqiEngine.isInCheck(after, Side.BLACK));
        assertTrue(XiangqiEngine.legalMoves(after, Side.BLACK).isEmpty(), "黑方无解，构成将死");
        assertEquals('R', after[1][4]);
        assertEquals(0, after[1][8]);
    }

    @Test
    void stalemateIsNoLegalMoveWithoutCheck() {
        char[][] board = XiangqiEngine.parseFen("4k4/3R1R3/9/9/9/4P4/9/9/9/4K4");
        assertFalse(XiangqiEngine.isInCheck(board, Side.BLACK));
        assertTrue(XiangqiEngine.legalMoves(board, Side.BLACK).isEmpty(), "黑将无路可走且未被将军，属于困毙");
    }

    @Test
    void crossedPawnMovesForwardAndSidewaysButNeverBack() {
        char[][] board = boardWithKings(0, 3);
        put(board, 4, 4, 'P');
        put(board, 6, 2, 'P');
        List<int[]> crossed = targetsFrom(XiangqiEngine.legalMoves(board, Side.RED), 4, 4);
        assertTrue(contains(crossed, 3, 4));
        assertTrue(contains(crossed, 4, 3));
        assertTrue(contains(crossed, 4, 5));
        assertFalse(contains(crossed, 5, 4), "兵不能后退");
        List<int[]> home = targetsFrom(XiangqiEngine.legalMoves(board, Side.RED), 6, 2);
        assertTrue(contains(home, 5, 2));
        assertFalse(contains(home, 6, 1));
        assertFalse(contains(home, 6, 3));
    }

    @Test
    void standardChineseNotationForOpeningMoves() {
        char[][] initial = XiangqiEngine.initialBoard();
        assertEquals("炮二平五", XiangqiNotation.describe(initial, new XiangqiMove(7, 7, 7, 4, 'C', '\0')));
        assertEquals("马八进七", XiangqiNotation.describe(initial, new XiangqiMove(9, 1, 7, 2, 'N', '\0')));
        assertEquals("马2进3", XiangqiNotation.describe(initial, new XiangqiMove(0, 1, 2, 2, 'n', '\0')));
        assertEquals("炮8平5", XiangqiNotation.describe(initial, new XiangqiMove(2, 7, 2, 4, 'c', '\0')));
        assertEquals("車1平2", XiangqiNotation.describe(initial, new XiangqiMove(0, 0, 0, 1, 'r', '\0')));
    }

    @Test
    void notationUsesFrontBackForSameFilePieces() {
        char[][] board = emptyBoard();
        put(board, 5, 4, 'R');
        put(board, 7, 4, 'R');
        assertEquals("前車平六", XiangqiNotation.describe(board, new XiangqiMove(5, 4, 5, 3, 'R', '\0')));
        assertEquals("后車平六", XiangqiNotation.describe(board, new XiangqiMove(7, 4, 7, 3, 'R', '\0')));
    }

    private static char[][] boardWithKings(int blackKingRow, int blackKingCol) {
        char[][] board = emptyBoard();
        put(board, 9, 4, 'K');
        put(board, blackKingRow, blackKingCol, 'k');
        return board;
    }

    private static char[][] emptyBoard() {
        return XiangqiEngine.parseFen("9/9/9/9/9/9/9/9/9/9");
    }

    private static void put(char[][] board, int row, int col, char piece) {
        board[row][col] = piece;
    }

    private static List<int[]> targetsFrom(List<XiangqiMove> moves, int fromRow, int fromCol) {
        return moves.stream()
                .filter(m -> m.fromRow() == fromRow && m.fromCol() == fromCol)
                .map(m -> new int[]{m.toRow(), m.toCol()})
                .toList();
    }

    private static boolean contains(List<int[]> points, int row, int col) {
        return points.stream().anyMatch(p -> p[0] == row && p[1] == col);
    }
}
