package com.ganxiangqi.ai;

import com.ganxiangqi.dto.GameVO;
import com.ganxiangqi.dto.MoveRequest;
import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import com.ganxiangqi.mapper.XqDataMapper;
import com.ganxiangqi.model.GameRecord;
import com.ganxiangqi.service.GameService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiTurnOrchestratorTest {

    private static final long GAME = 3L;
    private static final long ROOM = 7L;
    private static final long HUMAN = 9L;
    private static final long AI_ID = -103L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 27, 21, 0);

    private final XqDataMapper mapper = mock(XqDataMapper.class);
    private final GameService gameService = mock(GameService.class);
    private final AiPlayer player = mock(AiPlayer.class);
    private final AiProperties props = new AiProperties();
    private final XiangqiMove move = XiangqiEngine.legalMoves(XiangqiEngine.initialBoard(), Side.BLACK).get(7);
    private ExecutorService pool;
    private AiTurnOrchestrator orchestrator;

    @BeforeEach
    void setUp() {
        props.setMinThinkMillis(0);
        pool = Executors.newSingleThreadExecutor();
        orchestrator = new AiTurnOrchestrator(gameService, mapper, player, props, pool);
    }

    @AfterEach
    void tearDown() {
        pool.shutdownNow();
    }

    @Test
    void legalPlayCommitsAiMoveWithTheSnapshotMoveCount() {
        GameRecord game = game("BLACK", 1, null);
        GameVO view = mock(GameVO.class);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(player.decide(game)).thenReturn(new AiPlayer.Decision(move, false, ""));
        when(gameService.aiMove(3L, AI_ID, new MoveRequest(move.fromRow(), move.fromCol(),
                move.toRow(), move.toCol()), 1, XiangqiEngine.INITIAL_FEN)).thenReturn(view);

        GameVO result = orchestrator.processTurn(GAME, 1);

        assertSame(view, result);
        ArgumentCaptor<MoveRequest> req = ArgumentCaptor.forClass(MoveRequest.class);
        verify(gameService).aiMove(org.mockito.ArgumentMatchers.eq(3L), org.mockito.ArgumentMatchers.eq(AI_ID),
                req.capture(), org.mockito.ArgumentMatchers.eq(1), org.mockito.ArgumentMatchers.eq(XiangqiEngine.INITIAL_FEN));
        assertEquals(move.fromRow(), req.getValue().fromRow());
        assertEquals(move.fromCol(), req.getValue().fromCol());
        assertEquals(move.toRow(), req.getValue().toRow());
        assertEquals(move.toCol(), req.getValue().toCol());
    }

    @Test
    void staleSnapshotAfterThinkingIsNeverCommitted() {
        GameRecord thinking = game("BLACK", 1, null);
        GameRecord alreadyChanged = game("RED", 2, null);
        XiangqiMove chosen = move;
        when(mapper.findGameById(GAME)).thenReturn(thinking, alreadyChanged);
        when(player.decide(any())).thenAnswer(invocation -> new AiPlayer.Decision(chosen, true, "棋理"));

        assertNull(orchestrator.processTurn(GAME, 1));
        verify(gameService, never()).aiMove(anyLong(), anyLong(), any(), anyInt(), any());
    }

    @Test
    void undoThenADifferentMoveWithTheSameMoveCountStillRejectsTheOldAiThinking() {
        XiangqiMove firstRedMove = XiangqiEngine.legalMoves(XiangqiEngine.initialBoard(), Side.RED).get(0);
        XiangqiMove differentRedMove = XiangqiEngine.legalMoves(XiangqiEngine.initialBoard(), Side.RED).get(1);
        String afterFirstRedMove = XiangqiEngine.toFen(
                XiangqiEngine.applyMove(XiangqiEngine.initialBoard(), firstRedMove));
        String afterDifferentRedMove = XiangqiEngine.toFen(
                XiangqiEngine.applyMove(XiangqiEngine.initialBoard(), differentRedMove));
        GameRecord thinking = game("BLACK", 1, null, afterFirstRedMove);
        // 红方悔棋后改走另一着：又回到 BLACK 行棋、手数同为 1、无待回应申请，只有棋盘不同。
        GameRecord sameCountDifferentPosition = game("BLACK", 1, null, afterDifferentRedMove);
        when(mapper.findGameById(GAME)).thenReturn(thinking, sameCountDifferentPosition);
        when(player.decide(any())).thenAnswer(invocation -> new AiPlayer.Decision(move, true, "棋理"));

        assertNull(orchestrator.processTurn(GAME, 1));
        verify(gameService, never()).aiMove(anyLong(), anyLong(), any(), anyInt(), any());
    }

    @Test
    void skipsWhenNotAiTurnWrongVersionOrUndoPending() {
        when(mapper.findGameById(GAME)).thenReturn(
                game("RED", 1, null),
                game("BLACK", 2, null),
                game("BLACK", 1, HUMAN));
        assertNull(orchestrator.processTurn(GAME, 1));
        assertNull(orchestrator.processTurn(GAME, 1), "快照已经多走了一手");
        assertNull(orchestrator.processTurn(GAME, 1), "等待人类回应悔棋期间 AI 不走");
        verify(player, never()).decide(any());
        verify(gameService, never()).aiMove(anyLong(), anyLong(), any(), anyInt(), any());
    }

    @Test
    void eventRunsAsynchronouslyAndCommitsExactlyOnce() throws Exception {
        GameRecord game = game("BLACK", 1, null);
        GameVO view = mock(GameVO.class);
        CountDownLatch done = new CountDownLatch(1);
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(player.decide(game)).thenReturn(new AiPlayer.Decision(move, false, ""));
        when(gameService.aiMove(anyLong(), anyLong(), any(), anyInt(), any())).thenAnswer(invocation -> {
            done.countDown();
            return view;
        });

        orchestrator.onAiTurn(new AiTurnEvent(GAME, 1, AI_ID));

        assertTrue(done.await(2, TimeUnit.SECONDS), "AI 应在后台线程落子，不阻塞玩家请求");
        verify(gameService).aiMove(3L, AI_ID, new MoveRequest(move.fromRow(), move.fromCol(),
                move.toRow(), move.toCol()), 1, XiangqiEngine.INITIAL_FEN);
    }

    @Test
    void recoveryScanRequestsOnlyActiveAiTurnsThroughTheSamePipeline() throws Exception {
        GameRecord game = game("BLACK", 1, null);
        GameVO view = mock(GameVO.class);
        CountDownLatch done = new CountDownLatch(1);
        when(mapper.listActiveAiGames()).thenReturn(List.of(game));
        when(mapper.findGameById(GAME)).thenReturn(game);
        when(player.decide(game)).thenReturn(new AiPlayer.Decision(move, false, ""));
        when(gameService.aiMove(anyLong(), anyLong(), any(), anyInt(), any())).thenAnswer(invocation -> {
            done.countDown();
            return view;
        });

        orchestrator.recoverPending();

        assertTrue(done.await(2, TimeUnit.SECONDS), "重启/瞬时失败后扫描应自动续上 AI 回合");
    }

    private static GameRecord game(String sideToMove, int moveCount, Long undoUserId) {
        return game(sideToMove, moveCount, undoUserId, XiangqiEngine.INITIAL_FEN);
    }

    private static GameRecord game(String sideToMove, int moveCount, Long undoUserId, String boardFen) {
        return new GameRecord(GAME, ROOM, HUMAN, AI_ID, boardFen, sideToMove,
                GameRecord.STATUS_PLAYING, null, null, moveCount, moveCount, null, null, null, null,
                NOW, NOW, null, undoUserId);
    }
}
