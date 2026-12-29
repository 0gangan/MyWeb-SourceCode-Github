package com.ganxiangqi.ai;

import com.ganxiangqi.common.BusinessException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Locale;

/**
 * 中国象棋 AI 棋手的固定身份与难度。
 *
 * <p>AI 没有 sys 账号，使用保留的负数 userId 入座黑方；所有现有棋手权限校验仍按
 * userId 比较，因此不需要给 AI 开后门。正数 userId 永远属于真实用户。</p>
 */
@Getter
@RequiredArgsConstructor
public enum AiLevel {
    BEGINNER(-101L, "BEGINNER", "入门", "AI小淦 · 入门", 1, 220L,
            "熟悉规则，轻松对弈"),
    INTERMEDIATE(-102L, "INTERMEDIATE", "进阶", "AI小淦 · 进阶", 3, 800L,
            "攻守均衡，认真拆招"),
    MASTER(-103L, "MASTER", "高手", "AI小淦 · 高手", 5, 1800L,
            "多步推演，棋力较量");

    public static final AiLevel DEFAULT = INTERMEDIATE;

    private final Long userId;
    private final String code;
    private final String label;
    private final String nickname;
    private final int searchDepth;
    private final long thinkBudgetMillis;
    private final String description;

    public static boolean isAiId(Long userId) {
        return userId != null && userId < 0L;
    }

    public static AiLevel fromUserId(Long userId) {
        if (userId == null) {
            return null;
        }
        for (AiLevel level : values()) {
            if (level.userId.equals(userId)) {
                return level;
            }
        }
        return null;
    }

    /** 只用于展示；未知负数也显示为 AI，绝不会回查 sys 用户目录。 */
    public static String displayNameForId(Long userId) {
        AiLevel level = fromUserId(userId);
        return level != null ? level.nickname : "AI小淦";
    }

    public static AiLevel resolve(String code) {
        if (code == null || code.isBlank()) {
            return DEFAULT;
        }
        String normalized = code.trim().toUpperCase(Locale.ROOT);
        for (AiLevel level : values()) {
            if (level.code.equals(normalized)) {
                return level;
            }
        }
        throw new BusinessException("请选择有效的 AI 难度");
    }
}
