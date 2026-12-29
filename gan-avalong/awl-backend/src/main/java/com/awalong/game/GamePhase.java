package com.awalong.game;

/**
 * 对局阶段状态机。
 *
 * <pre>
 * WAITING(等待) → NIGHT(黑夜) → PROPOSE(提名) → TEAM_VOTE(名单投票)
 *   → QUEST(任务执行) → 循环 5 轮
 *   →（好人3胜）ASSASSIN(刺杀) → FINISHED(结束)
 *   →（坏人3败）FINISHED(结束)
 * </pre>
 */
public enum GamePhase {
    /** 等待开局 */
    WAITING,
    /** 黑夜认人阶段 */
    NIGHT,
    /** 队长提名队员 */
    PROPOSE,
    /** 全员对名单投票 */
    TEAM_VOTE,
    /** 队员执行任务（投成功/失败） */
    QUEST,
    /** 刺杀梅林阶段 */
    ASSASSIN,
    /** 对局结束 */
    FINISHED;
}
