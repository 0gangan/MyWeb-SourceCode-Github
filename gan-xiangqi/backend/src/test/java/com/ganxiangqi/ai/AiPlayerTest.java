package com.ganxiangqi.ai;

import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import com.ganxiangqi.mapper.XqDataMapper;
import com.ganxiangqi.model.GameRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiPlayerTest {

    private LangChainMoveAdvisor advisor;
    private LocalChessEngine engine;
    private XqDataMapper mapper;
    private AiPlayer player;
    private GameRecord game;
    private char[][] board;
    private List<XiangqiMove> legal;

    @BeforeEach
    void setUp() {
        advisor = mock(LangChainMoveAdvisor.class);
        engine = mock(LocalChessEngine.class);
        mapper = mock(XqDataMapper.class);
        player = new AiPlayer(advisor, engine, mapper);
        board = XiangqiEngine.initialBoard();
        legal = XiangqiEngine.legalMoves(board, Side.BLACK);
        LocalDateTime now = LocalDateTime.of(2026, 12, 27, 21, 0);
        game = new GameRecord(3L, 7L, 9L, AiLevel.INTERMEDIATE.getUserId(), XiangqiEngine.INITIAL_FEN,
                "BLACK", GameRecord.STATUS_PLAYING, null, null, 1, 1, null, null, null, null,
                now, now, null, null);
        when(mapper.listMoves(3L)).thenReturn(List.of());
    }

    @Test
    void llmChoiceWinsWhenItReturnsAValidatedMove() {
        XiangqiMove move = legal.get(3);
        when(advisor.suggest(any(), eq(Side.BLACK), anyList(), anyList()))
                .thenReturn(Optional.of(new LangChainMoveAdvisor.Decision(move, "抢先出子")));

        AiPlayer.Decision decision = player.decide(game);

        assertTrue(decision.llm());
        assertSame(move, decision.move());
        assertEquals("抢先出子", decision.comment());
        verify(engine, never()).chooseMove(any(), any(), any());
    }

    @Test
    void unavailableOrFailingModelFallsBackToLocalEngineAtGameDifficulty() {
        XiangqiMove local = legal.get(5);
        when(advisor.suggest(any(), eq(Side.BLACK), anyList(), anyList())).thenReturn(Optional.empty());
        when(engine.chooseMove(any(char[][].class), eq(Side.BLACK), eq(AiLevel.INTERMEDIATE)))
                .thenReturn(Optional.of(local));

        AiPlayer.Decision decision = player.decide(game);

        assertFalse(decision.llm());
        assertSame(local, decision.move());
        assertEquals("", decision.comment());
        verify(engine).chooseMove(any(char[][].class), eq(Side.BLACK), eq(AiLevel.INTERMEDIATE));
    }

    @Test
    void refusesNonAiGameAndUnexpectedMissingLocalMove() {
        LocalDateTime now = LocalDateTime.now();
        GameRecord human = new GameRecord(3L, 7L, 9L, 11L, XiangqiEngine.INITIAL_FEN,
                "BLACK", GameRecord.STATUS_PLAYING, null, null, 1, 1, null, null, null, null, now, now, null, null);
        assertThrows(IllegalArgumentException.class, () -> player.decide(human));

        when(advisor.suggest(any(), eq(Side.BLACK), anyList(), anyList())).thenReturn(Optional.empty());
        when(engine.chooseMove(any(char[][].class), eq(Side.BLACK), eq(AiLevel.INTERMEDIATE)))
                .thenReturn(Optional.empty());
        assertThrows(IllegalStateException.class, () -> player.decide(game));
    }
}
