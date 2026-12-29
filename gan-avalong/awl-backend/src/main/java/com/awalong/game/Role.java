package com.awalong.game;

import lombok.Getter;

/**
 * 游戏角色枚举。
 *
 * <p>角色名与《规则.txt》保持一致。</p>
 */
@Getter
public enum Role {
    /** 梅林：能识别坏人（但看不到莫德雷德） */
    MERLIN("梅林"),
    /** 派西维尔：知道谁是梅林、谁是莫甘娜，但无法区分二者 */
    PERCIVAL("派西维尔"),
    /** 平民：无特殊能力 */
    SERVANT("平民"),
    /** 莫甘娜：会伪装成梅林 */
    MORGANA("莫甘娜"),
    /** 刺客：游戏结束时刺杀梅林 */
    ASSASSIN("刺客"),
    /** 莫德雷德：对梅林隐形 */
    MORDRED("莫德雷德"),
    /** 奥伯伦：不认识其他坏人，其他坏人也不认识他 */
    OBERON("奥伯伦");

    private final String displayName;

    Role(String displayName) {
        this.displayName = displayName;
    }
}
