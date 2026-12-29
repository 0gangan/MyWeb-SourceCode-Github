package com.ganxiangqi.service;

import com.ganxiangqi.common.BusinessException;
import com.ganxiangqi.dto.GameVO;
import com.ganxiangqi.dto.MoveRequest;
import com.ganxiangqi.dto.UndoRequestVO;
import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import com.ganxiangqi.engine.XiangqiNotation;
import com.ganxiangqi.model.GameRecord;
import com.ganxiangqi.model.MoveRecord;
import com.ganxiangqi.model.RoomRecord;
import com.ganxiangqi.mapper.XqDataMapper;
import com.ganxiangqi.ws.GameMessage;
import com.ganxiangqi.ws.WsPublisher;
import com.gansys.auth.SysAuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 悔棋服务测试：申请 / 同意 / 拒绝 / 撤销 / 落子互斥，以及回退后的棋盘、轮次和棋谱一致性。
 */
@ExtendWith(MockitoExtension.class)
class GameServiceUndoTests {

    private static final long RED = 9L;
    private static final long BLACK = 11L;
    private static final long ROOM = 7L;
    private static final long GAME = 3L;
    private static final String CODE = "654321";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 26, 16, 0);
    private static final List<MoveRecord> MOVES = buildMoves();

    @Mock
    private XqDataMapper mapper;
    @Mock
    private RoomService roomService;
    @Mock
    private SysAuthService sysAuthService;
    @Mock
    private WsPublisher wsPublisher;

    private GameService service;

    @BeforeEach
    void setUp() {
        service = new GameService(mapper, roomService, new XqLocks(), sysAuthService, wsPublisher);
        lenient().when(roomService.requireRoom(ROOM)).thenReturn(room());
        lenient().when(sysAuthService.username(RED)).thenReturn("红方玩家");
        lenient().when(sysAuthService.username(BLACK)).thenReturn("黑方玩家");
    }

    @Test
    void requestUndo_afterOwnLatestMove_requestsOnePlyFromOpponent() {
        GameRecord game = gameFromMoves(1, null);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(mapper.listMoves(GAME)).thenReturn(MOVES.subList(0, 1));

        GameVO vo = service.requestUndo(GAME, RED);

        UndoRequestVO pending = vo.undoRequest();
        assertNotNull(pending, "申请后应返回待回应的悔棋状态，前端靠 WebSocket/轮询同步");
        assertEquals(RED, pending.userId());
        assertEquals("红方玩家", pending.nickname());
        assertEquals("RED", pending.side());
        assertEquals(1, pending.undoPlies());
        assertEquals(expectedRow(MOVES.get(0).fenAfter(), 0), vo.board().get(0));

        ArgumentCaptor<GameRecord> saved = ArgumentCaptor.forClass(GameRecord.class);
        verify(mapper).updateGame(saved.capture());
        assertEquals(RED, saved.getValue().undoRequestUserId());
        assertEquals(1, saved.getValue().moveCount(), "申请阶段只记录状态，不立即改动棋盘");
        assertEquals(MOVES.get(0).fenAfter(), saved.getValue().boardFen());
        verify(mapper, never()).deleteMovesAfter(anyLong(), anyInt());
        verify(wsPublisher).toGame(eq(GAME), any(GameMessage.class));
    }

    @Test
    void requestUndo_afterOpponentReplied_requestsTwoPlies() {
        GameRecord game = gameFromMoves(2, null);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(mapper.listMoves(GAME)).thenReturn(MOVES.subList(0, 2));

        GameVO vo = service.requestUndo(GAME, RED);

        assertNotNull(vo.undoRequest());
        assertEquals(RED, vo.undoRequest().userId());
        assertEquals(2, vo.undoRequest().undoPlies(), "红方已走一步、黑方应了一步，需要一起撤回才能回到红方上次走棋前");
        assertEquals(2, vo.moveCount(), "等待回应时棋盘保持现状");
    }

    @Test
    void requestUndo_rejectsNonPlayerNoOwnMoveFinishedAndPendingConflict() {
        when(mapper.findGameById(GAME)).thenReturn(gameFromMoves(0, null));
        BusinessException noMove = assertThrows(BusinessException.class, () -> service.requestUndo(GAME, RED));
        assertEquals("你还没有走过棋，无法悔棋", noMove.getMessage());

        when(mapper.findGameById(GAME)).thenReturn(gameFromMoves(1, null));
        BusinessException spectator = assertThrows(BusinessException.class, () -> service.requestUndo(GAME, 99L));
        assertEquals(403, spectator.getCode());
        assertTrue(spectator.getMessage().contains("不是本局棋手"));

        GameRecord finished = gameFromMoves(1, null);
        GameRecord redWin = new GameRecord(finished.id(), finished.roomId(), finished.redUserId(), finished.blackUserId(),
                finished.boardFen(), finished.sideToMove(), GameRecord.STATUS_RED_WIN, "将死", RED,
                finished.moveCount(), finished.noCapturePlies(), finished.lastFromRow(), finished.lastFromCol(),
                finished.lastToRow(), finished.lastToCol(), finished.createdAt(), finished.updatedAt(), NOW, null);
        when(mapper.findGameById(GAME)).thenReturn(redWin);
        BusinessException ended = assertThrows(BusinessException.class, () -> service.requestUndo(GAME, RED));
        assertEquals("对局已结束，无法悔棋", ended.getMessage());

        when(mapper.findGameById(GAME)).thenReturn(gameFromMoves(2, RED));
        BusinessException duplicate = assertThrows(BusinessException.class, () -> service.requestUndo(GAME, RED));
        assertTrue(duplicate.getMessage().contains("已发送"));
        BusinessException otherPending = assertThrows(BusinessException.class, () -> service.requestUndo(GAME, BLACK));
        assertTrue(otherPending.getMessage().contains("对方已申请悔棋"));
        verify(mapper, never()).updateGame(any());
    }

    @Test
    void requestUndo_afterBlackOwnLatestMove_usesBlackSide() {
        GameRecord game = gameFromMoves(2, null);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(mapper.listMoves(GAME)).thenReturn(MOVES.subList(0, 2));

        GameVO vo = service.requestUndo(GAME, BLACK);

        assertNotNull(vo.undoRequest());
        assertEquals(BLACK, vo.undoRequest().userId());
        assertEquals("BLACK", vo.undoRequest().side());
        assertEquals("黑方玩家", vo.undoRequest().nickname());
        assertEquals(1, vo.undoRequest().undoPlies());
    }

    @Test
    void acceptUndo_onFirstRound_rollsBackBothPliesToInitialPosition() {
        GameRecord game = gameFromMoves(2, RED);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(mapper.listMoves(GAME)).thenReturn(MOVES.subList(0, 2), List.of());

        GameVO vo = service.respondUndo(GAME, BLACK, true);

        assertNull(vo.undoRequest());
        assertEquals(GameRecord.STATUS_PLAYING, vo.status());
        assertEquals("RED", vo.sideToMove());
        assertEquals(0, vo.moveCount());
        assertEquals(0, vo.noCapturePlies());
        assertNull(vo.lastMove());
        assertTrue(vo.moves().isEmpty());
        assertEquals(List.of(expectedRow(XiangqiEngine.INITIAL_FEN, 0)), List.of(vo.board().get(0)));

        ArgumentCaptor<GameRecord> saved = ArgumentCaptor.forClass(GameRecord.class);
        verify(mapper).updateGame(saved.capture());
        GameRecord result = saved.getValue();
        assertEquals(XiangqiEngine.INITIAL_FEN, result.boardFen());
        assertEquals("RED", result.sideToMove());
        assertEquals(0, result.moveCount());
        assertEquals(0, result.noCapturePlies());
        assertNull(result.lastFromRow());
        assertNull(result.lastFromCol());
        assertNull(result.lastToRow());
        assertNull(result.lastToCol());
        assertNull(result.undoRequestUserId());
        assertNull(result.endedAt());
        assertNull(result.winnerUserId());
        verify(mapper).deleteMovesAfter(GAME, 0);
        verify(wsPublisher).toGame(eq(GAME), any(GameMessage.class));
    }

    @Test
    void acceptUndo_keepsEarlierMovesWhenUndoingOnePly() {
        GameRecord game = gameFromMoves(4, BLACK);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(mapper.listMoves(GAME)).thenReturn(MOVES.subList(0, 4), MOVES.subList(0, 3));

        GameVO vo = service.respondUndo(GAME, RED, true);

        assertEquals("BLACK", vo.sideToMove(), "黑方申请撤回自己刚走的第 4 手，回到黑方走棋");
        assertEquals(3, vo.moveCount());
        assertEquals(3, vo.noCapturePlies());
        assertEquals(MOVES.get(2).fenAfter(), savedBoardFen());
        assertEquals(MOVES.get(2).moveNo(), vo.lastMove().moveNo());
        assertEquals(3, vo.moves().size());
        verify(mapper).deleteMovesAfter(GAME, 3);
        assertNull(vo.undoRequest());
    }

    @Test
    void acceptUndo_rollsBackTwoPliesToBeforeRequesterLastMove() {
        GameRecord game = gameFromMoves(4, RED);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(mapper.listMoves(GAME)).thenReturn(MOVES.subList(0, 4), MOVES.subList(0, 2));

        GameVO vo = service.respondUndo(GAME, BLACK, true);

        assertEquals("RED", vo.sideToMove(), "回到红方第 3 手之前，轮到红方重新走棋");
        assertEquals(2, vo.moveCount());
        assertEquals(2, vo.noCapturePlies());
        assertEquals(MOVES.get(1).fenAfter(), savedBoardFen());
        assertEquals(MOVES.get(1).moveNo(), vo.lastMove().moveNo());
        assertEquals(2, vo.moves().size());
        verify(mapper).deleteMovesAfter(GAME, 2);
        assertNull(vo.undoRequest());
    }

    @Test
    void acceptUndo_recomputesNoCapturePliesFromKeptMoveRecords() {
        MoveRecord redCapture = copyWithCaptured(MOVES.get(0), "p");
        MoveRecord blackReply = MOVES.get(1);
        List<MoveRecord> moves = List.of(redCapture, blackReply);
        GameRecord game = gameFromMoves(moves, BLACK);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(mapper.listMoves(GAME)).thenReturn(moves, List.of(redCapture));

        GameVO vo = service.respondUndo(GAME, RED, true);

        assertEquals(1, vo.moveCount());
        assertEquals(0, vo.noCapturePlies(), "保留的最后一手是吃子，连续未吃子应清零，不能沿用旧值");
        assertEquals(redCapture.fenAfter(), savedBoardFen());
        verify(mapper).deleteMovesAfter(GAME, 1);
    }

    @Test
    void rejectUndo_clearsPendingWithoutTouchingBoardOrHistory() {
        GameRecord game = gameFromMoves(2, RED);
        when(mapper.findGameById(GAME)).thenReturn(game);

        GameVO vo = service.respondUndo(GAME, BLACK, false);

        assertNull(vo.undoRequest());
        assertEquals(2, vo.moveCount());
        assertEquals("RED", vo.sideToMove());
        ArgumentCaptor<GameRecord> saved = ArgumentCaptor.forClass(GameRecord.class);
        verify(mapper).updateGame(saved.capture());
        assertNull(saved.getValue().undoRequestUserId());
        assertEquals(game.boardFen(), saved.getValue().boardFen());
        verify(mapper, never()).deleteMovesAfter(anyLong(), anyInt());
    }

    @Test
    void respondUndo_requiresOpponentValidPendingAndBooleanAccept() {
        when(mapper.findGameById(GAME)).thenReturn(gameFromMoves(2, RED));
        BusinessException self = assertThrows(BusinessException.class, () -> service.respondUndo(GAME, RED, true));
        assertTrue(self.getMessage().contains("等待对方回应"));
        BusinessException missingChoice = assertThrows(BusinessException.class, () -> service.respondUndo(GAME, BLACK, null));
        assertTrue(missingChoice.getMessage().contains("请选择同意或拒绝"));
        BusinessException spectator = assertThrows(BusinessException.class, () -> service.respondUndo(GAME, 99L, true));
        assertEquals(403, spectator.getCode());

        when(mapper.findGameById(GAME)).thenReturn(gameFromMoves(2, null));
        BusinessException none = assertThrows(BusinessException.class, () -> service.respondUndo(GAME, BLACK, true));
        assertTrue(none.getMessage().contains("没有待处理的悔棋申请"));
        verify(mapper, never()).updateGame(any());
    }

    @Test
    void cancelUndo_onlyRequesterCanCancelAndClearsPending() {
        when(mapper.findGameById(GAME)).thenReturn(gameFromMoves(2, RED));
        BusinessException other = assertThrows(BusinessException.class, () -> service.cancelUndo(GAME, BLACK));
        assertEquals(403, other.getCode());
        assertTrue(other.getMessage().contains("只有申请人"));
        verify(mapper, never()).updateGame(any());

        GameVO vo = service.cancelUndo(GAME, RED);
        assertNull(vo.undoRequest());
        assertEquals(2, vo.moveCount());
        ArgumentCaptor<GameRecord> saved = ArgumentCaptor.forClass(GameRecord.class);
        verify(mapper).updateGame(saved.capture());
        assertNull(saved.getValue().undoRequestUserId());
        verify(mapper, never()).deleteMovesAfter(anyLong(), anyInt());
    }

    @Test
    void moveWhileUndoPending_isBlockedBeforeBoardValidation() {
        when(mapper.findGameById(GAME)).thenReturn(gameFromMoves(1, RED));
        BusinessException blocked = assertThrows(BusinessException.class,
                () -> service.move(GAME, BLACK, (MoveRequest) null));
        assertTrue(blocked.getMessage().contains("请先处理"));
        verify(mapper, never()).updateGame(any());
        verify(mapper, never()).insertMove(any());
    }

    @Test
    void resignWhileUndoPending_clearsPendingAndEndsGame() {
        GameRecord game = gameFromMoves(1, RED);
        when(mapper.findGameById(GAME)).thenReturn(game);

        GameVO vo = service.resign(GAME, BLACK);

        assertEquals(GameRecord.STATUS_RED_WIN, vo.status());
        assertNull(vo.undoRequest());
        ArgumentCaptor<GameRecord> saved = ArgumentCaptor.forClass(GameRecord.class);
        verify(mapper).updateGame(saved.capture());
        assertNull(saved.getValue().undoRequestUserId());
        verify(roomService).broadcastRoom(any(RoomRecord.class));
    }

    private String savedBoardFen() {
        ArgumentCaptor<GameRecord> saved = ArgumentCaptor.forClass(GameRecord.class);
        verify(mapper).updateGame(saved.capture());
        return saved.getValue().boardFen();
    }

    private static String expectedRow(String fen, int row) {
        char[][] board = XiangqiEngine.parseFen(fen);
        return new String(board[row]).replace('\0', '0');
    }

    private static RoomRecord room() {
        return new RoomRecord(ROOM, CODE, RED, RED, BLACK, RoomRecord.STATUS_PLAYING, GAME, NOW, NOW);
    }

    private static GameRecord gameFromMoves(int count, Long undoRequestUserId) {
        return gameFromMoves(MOVES.subList(0, count), undoRequestUserId);
    }

    private static GameRecord gameFromMoves(List<MoveRecord> moves, Long undoRequestUserId) {
        MoveRecord last = moves.isEmpty() ? null : moves.get(moves.size() - 1);
        String fen = last == null ? XiangqiEngine.INITIAL_FEN : last.fenAfter();
        String sideToMove = moves.size() % 2 == 0 ? "RED" : "BLACK";
        int noCapture = 0;
        for (MoveRecord move : moves) {
            noCapture = move.captured() == null ? noCapture + 1 : 0;
        }
        return new GameRecord(GAME, ROOM, RED, BLACK, fen, sideToMove, GameRecord.STATUS_PLAYING,
                null, null, moves.size(), noCapture,
                last == null ? null : last.fromRow(), last == null ? null : last.fromCol(),
                last == null ? null : last.toRow(), last == null ? null : last.toCol(),
                NOW, NOW, null, undoRequestUserId);
    }

    private static MoveRecord copyWithCaptured(MoveRecord source, String captured) {
        return new MoveRecord(source.id(), source.gameId(), source.moveNo(), source.userId(), source.side(),
                source.piece(), captured, source.fromRow(), source.fromCol(), source.toRow(), source.toCol(),
                source.notation(), source.fenAfter(), source.createdAt());
    }

    /** 通过真实规则引擎生成 4 个合法半回合：红炮二平五、黑马2进3、红马二进三、黑卒5进1。 */
    private static List<MoveRecord> buildMoves() {
        int[][] coords = {{7, 7, 7, 4}, {0, 7, 2, 6}, {9, 7, 7, 6}, {3, 4, 4, 4}};
        List<MoveRecord> moves = new ArrayList<>();
        String fen = XiangqiEngine.INITIAL_FEN;
        Side side = Side.RED;
        for (int i = 0; i < coords.length; i++) {
            int[] c = coords[i];
            char[][] board = XiangqiEngine.parseFen(fen);
            XiangqiMove chosen = null;
            for (XiangqiMove candidate : XiangqiEngine.legalMoves(board, side)) {
                if (candidate.fromRow() == c[0] && candidate.fromCol() == c[1]
                        && candidate.toRow() == c[2] && candidate.toCol() == c[3]) {
                    chosen = candidate;
                    break;
                }
            }
            if (chosen == null) {
                throw new IllegalStateException("测试棋谱不是合法走法: " + java.util.Arrays.toString(c));
            }
            String notation = XiangqiNotation.describe(board, chosen);
            String after = XiangqiEngine.toFen(XiangqiEngine.applyMove(board, chosen));
            moves.add(new MoveRecord((long) (i + 1), GAME, i + 1, side == Side.RED ? RED : BLACK,
                    side.name(), String.valueOf(chosen.piece()),
                    chosen.captured() == 0 ? null : String.valueOf(chosen.captured()),
                    c[0], c[1], c[2], c[3], notation, after, NOW.plusSeconds(i + 1)));
            fen = after;
            side = side.opposite();
        }
        return List.copyOf(moves);
    }
}
