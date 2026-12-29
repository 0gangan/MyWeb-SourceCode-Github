package com.ganxiangqi.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ganxiangqi.engine.Side;
import com.ganxiangqi.engine.XiangqiEngine;
import com.ganxiangqi.engine.XiangqiMove;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LangChainMoveAdvisorTest {

    private XiangqiAiAssistant assistant;
    private AiProperties props;
    private LangChainMoveAdvisor advisor;
    private char[][] board;
    private List<XiangqiMove> legal;

    @BeforeEach
    void setUp() {
        assistant = mock(XiangqiAiAssistant.class);
        props = new AiProperties();
        props.setLlmEnabled(true);
        props.setApiKey("test-key-never-used");
        advisor = new LangChainMoveAdvisor(assistant, new ObjectMapper(), props);
        board = XiangqiEngine.initialBoard();
        legal = XiangqiEngine.legalMoves(board, Side.RED);
    }

    @Test
    void noKeyOrDisabledMeansNoModelCallAndFallback() {
        props.setApiKey("");
        assertFalse(advisor.isAvailable());
        assertTrue(advisor.suggest(board, Side.RED, legal, List.of()).isEmpty());

        props.setApiKey("some-key");
        props.setLlmEnabled(false);
        assertFalse(advisor.isAvailable());
        assertTrue(advisor.suggest(board, Side.RED, legal, List.of()).isEmpty());
        verify(assistant, never()).chooseMove(anyString());
    }

    @Test
    void acceptsFencedJsonAndMapsOneBasedMoveIdToTheRealLegalMove() {
        when(assistant.chooseMove(anyString()))
                .thenReturn("```json\n{\"moveId\":\"M02\",\"comment\":\"  控制\\n中路  \"}\n```");

        Optional<LangChainMoveAdvisor.Decision> result = advisor.suggest(board, Side.RED, legal, List.of());

        assertTrue(result.isPresent());
        assertSame(legal.get(1), result.get().move());
        assertEquals("控制 中路", result.get().comment());
        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(assistant).chooseMove(prompt.capture());
        assertTrue(prompt.getValue().contains("本局你执红方（先手）"));
        assertTrue(prompt.getValue().contains("M44 |"));
        assertTrue(prompt.getValue().contains("只返回 JSON"));
    }

    @Test
    void supportsNumericIdAndMoveTagInsideExplanation() {
        when(assistant.chooseMove(anyString())).thenReturn("{\"moveId\":\"7\",\"comment\":\"稳\"}");
        assertSame(legal.get(6), advisor.suggest(board, Side.RED, legal, List.of()).orElseThrow().move());

        XiangqiAiAssistant second = mock(XiangqiAiAssistant.class);
        when(second.chooseMove(anyString())).thenReturn("我建议走 m03，比较稳健。");
        LangChainMoveAdvisor tolerant = new LangChainMoveAdvisor(second, new ObjectMapper(), props);
        assertSame(legal.get(2), tolerant.suggest(board, Side.RED, legal, List.of()).orElseThrow().move());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "   ",
            "not json at all",
            "{\"moveId\":\"M00\",\"comment\":\"无此编号\"}",
            "{\"moveId\":\"M99\",\"comment\":\"越界\"}",
            "{\"moveId\":\"abc\",\"comment\":\"非法编号\"}",
            "{\"moveId\":\"M-1\",\"comment\":\"负数\"}",
            "{\"foo\":\"bar\"}"
    })
    void blankMalformedOrOutOfRangeOutputsFallBackSafely(String raw) {
        when(assistant.chooseMove(anyString())).thenReturn(raw);
        assertTrue(advisor.suggest(board, Side.RED, legal, List.of()).isEmpty());
    }

    @Test
    void upstreamExceptionAndNullReturnNeverEscape() {
        when(assistant.chooseMove(anyString())).thenThrow(new IllegalStateException("upstream secret body"));
        assertTrue(advisor.suggest(board, Side.RED, legal, List.of()).isEmpty());
    }

    @Test
    void commentIsSingleLineAndBounded() {
        when(assistant.chooseMove(anyString())).thenReturn(
                "{\"moveId\":\"M01\",\"comment\":\"第一行\\n第二行\\u0007" + "长".repeat(120) + "\"}");
        String comment = advisor.suggest(board, Side.RED, legal, List.of()).orElseThrow().comment();
        assertEquals(81, comment.length(), "最多 80 个字符加省略号");
        assertTrue(comment.startsWith("第一行 第二行"));
        assertTrue(comment.endsWith("…"));
        assertFalse(comment.contains("\n"));
    }

    @Test
    void noLegalMovesMeansEmptyEvenWithAvailableModel() {
        assertTrue(advisor.suggest(board, Side.RED, List.of(), List.of()).isEmpty());
        verify(assistant, never()).chooseMove(anyString());
    }
}
