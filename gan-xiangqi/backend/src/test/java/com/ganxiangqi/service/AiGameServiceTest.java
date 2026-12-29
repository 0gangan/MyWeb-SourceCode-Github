package com.ganxiangqi.service;

import com.ganxiangqi.ai.AiLevel;
import com.ganxiangqi.ai.AiProperties;
import com.ganxiangqi.dto.AiInfoVO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AiGameServiceTest {

    @Test
    void infoListsAllThreeSelectableLevelsIncludingDefaultIntermediate() {
        AiProperties props = new AiProperties();
        props.setApiKey("");
        AiInfoVO info = new AiGameService(null, null, props).info();

        assertEquals(3, info.getLevels().size(), "大厅应展示入门、进阶、高手三档，不能漏掉默认的进阶档");
        assertEquals("BEGINNER", info.getLevels().get(0).getCode());
        assertEquals("INTERMEDIATE", info.getLevels().get(1).getCode());
        assertEquals("MASTER", info.getLevels().get(2).getCode());
        assertEquals("AI小淦 · 入门", info.getLevels().get(0).getNickname());
        assertEquals("AI小淦 · 进阶", info.getLevels().get(1).getNickname());
        assertEquals("AI小淦 · 高手", info.getLevels().get(2).getNickname());
        assertEquals("AI小淦", AiLevel.displayNameForId(-999L), "未知 AI 座位也只显示统一名称");
        assertFalse(info.isLlmAvailable());
        assertTrue(info.isLlmEnabled());
        assertEquals("local-fallback", info.getMode());
    }

    @Test
    void infoMarksLangChainModelAvailableWhenKeyIsConfiguredWithoutExposingIt() {
        AiProperties props = new AiProperties();
        props.setApiKey("super-secret-key-for-test");
        props.setModel("mock-chess");
        AiInfoVO info = new AiGameService(null, null, props).info();

        assertTrue(info.isLlmAvailable());
        assertEquals("langchain4j+local-fallback", info.getMode());
        assertEquals("mock-chess", info.getModel());
        assertFalse(info.getMessage().contains("super-secret-key-for-test"));
    }
}
