package com.gancoldher.engine;

import com.gancoldher.common.BusinessException;

/**
 * 十四张身份牌的静态牌面数据。
 *
 * <p>优先值越小越先结算；“遗体处理成功”即防腐区翻开后的 MP 总和达到本局目标值。</p>
 */
public enum CardType {
    ALIEN("外星人", -1, 1, 1,
            "持有此牌时：响应「秀才」能力时，可视为犯人。打出时无效果。",
            "若被拘禁，则获胜。"),
    INFECTED("感染者", 0, 2, 1,
            "若此牌打出后仍留在场上：在你的下个回合开始时，从遗体处理区取回 1 张牌。",
            "遗体处理失败时获胜。"),
    CULPRIT("犯人", 0, 3, 1,
            "此牌不能正面或背面主动打出，只能因其他卡牌能力而移动。",
            "未被拘禁时获胜。"),
    ACCOMPLICE("共犯者", 0, 3, 1,
            "将一张指向某玩家的疑惑牌转移给另一名玩家。",
            "犯人获胜时，你也获胜。"),
    PRESIDENT("学生会长", 3, 4, 1,
            "持有此牌的玩家先手；打出时没有额外效果。",
            "遗体处理成功时获胜。"),
    COMMITTEE("班委", 2, 4, 2,
            "选择另一名玩家，双方各选 1 张手牌，背面交换。",
            "遗体处理成功时获胜。"),
    SCHOLAR("秀才", 2, 4, 2,
            "除你以外所有玩家闭眼；犯人伸舌示意，然后所有人睁眼。",
            "遗体处理成功时获胜。"),
    DISCIPLINE("风纪委员", 1, 4, 2,
            "查看另一名玩家的全部手牌。",
            "遗体处理成功时获胜。"),
    HEALTH("保健委员", 1, 4, 2,
            "从另一名非保健委员玩家面前，取走 1 张正面打出的牌加入手牌。",
            "遗体处理成功时获胜。"),
    LADY("大小姐", 1, 4, 3,
            "随机抽取另一名玩家 1 张手牌，再将 1 张手牌背面交给对方。",
            "遗体处理成功时获胜。"),
    LIBRARY("图书委员", 1, 4, 3,
            "查看遗体处理区的所有牌，不能改变顺序。",
            "遗体处理成功时获胜。"),
    NEWS("新闻部", 1, 4, 3,
            "每名玩家各选 1 张手牌，背面传给左手边玩家。",
            "遗体处理成功时获胜。"),
    HOMEWARD("归家部", 0, 5, 3,
            "将遗体处理区的 1 张牌与自己手牌中的 1 张牌交换。",
            "无人获胜时获胜。");

    private final String displayName;
    private final int mp;
    private final int priority;
    private final int copies;
    private final String skill;
    private final String winCondition;

    CardType(String displayName, int mp, int priority, int copies, String skill, String winCondition) {
        this.displayName = displayName;
        this.mp = mp;
        this.priority = priority;
        this.copies = copies;
        this.skill = skill;
        this.winCondition = winCondition;
    }

    public String displayName() {
        return displayName;
    }

    public int mp() {
        return mp;
    }

    public int priority() {
        return priority;
    }

    public int copies() {
        return copies;
    }

    public String skill() {
        return skill;
    }

    public String winCondition() {
        return winCondition;
    }

    public String image() {
        return "/cards/" + displayName + ".png";
    }

    public static CardType fromKey(String key) {
        if (key == null) {
            throw new BusinessException("卡牌类型不能为空");
        }
        try {
            return CardType.valueOf(key);
        } catch (IllegalArgumentException e) {
            throw new BusinessException("未知的卡牌类型");
        }
    }

    /** 是否是“遗体处理成功时获胜”的优先级 4 身份。 */
    public boolean isSuccessPriority() {
        return priority == 4;
    }
}
