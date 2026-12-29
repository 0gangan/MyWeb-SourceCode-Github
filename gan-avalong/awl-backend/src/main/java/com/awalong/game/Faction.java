package com.awalong.game;

/**
 * 阵营枚举。
 */
public enum Faction {
    /** 好人（亚瑟王的忠臣） */
    GOOD,
    /** 坏人（莫德雷德的爪牙） */
    EVIL;

    public static Faction of(Role role) {
        return switch (role) {
            case MERLIN, PERCIVAL, SERVANT -> GOOD;
            case MORGANA, ASSASSIN, MORDRED, OBERON -> EVIL;
        };
    }
}
