package com.awalong.game;

import com.awalong.common.BusinessException;

import java.util.List;

import static com.awalong.game.Role.*;

/**
 * 阿瓦隆核心规则常量与查询。
 *
 * <p>数据来源《规则.txt》第六节、第九节。</p>
 */
public final class GameRule {

    private GameRule() {
    }

    /** 最少/最多玩家数 */
    public static final int MIN_PLAYERS = 5;
    public static final int MAX_PLAYERS = 10;

    /** 任务总轮数 */
    public static final int ROUNDS = 5;

    /** 率先达到的胜利次数 */
    public static final int WINS_TO_END = 3;

    /** 同一轮连续提案被否决的上限，达到则坏人获胜 */
    public static final int MAX_FAILED_PROPOSALS = 5;

    /** 各人数下每轮队伍人数（下标 0 = 5 人，下标 1 = 6 人，…；每行 5 轮） */
    private static final int[][] TEAM_SIZE = {
            {2, 3, 2, 3, 3}, // 5 人
            {2, 3, 4, 3, 4}, // 6 人
            {2, 3, 3, 4, 4}, // 7 人
            {3, 4, 4, 5, 5}, // 8 人
            {3, 4, 4, 5, 5}, // 9 人
            {3, 4, 4, 5, 5}  // 10 人
    };

    /** 本轮任务所需队伍人数（round 为 0 基，取值 0~4） */
    public static int teamSize(int playerCount, int round) {
        checkPlayerCount(playerCount);
        return TEAM_SIZE[playerCount - MIN_PLAYERS][round];
    }

    /** 本轮任务失败所需的失败票数 */
    public static int failsRequired(int playerCount, int round) {
        checkPlayerCount(playerCount);
        // 特例：7 人及以上，第 4 次任务（round=3）需要 2 张失败票
        return (playerCount >= 7 && round == 3) ? 2 : 1;
    }

    /** 各人数下的标准角色构成（顺序无意义，实际发放时随机打乱） */
    public static List<Role> roleComposition(int playerCount) {
        checkPlayerCount(playerCount);
        return switch (playerCount) {
            case 5 -> List.of(MERLIN, PERCIVAL, SERVANT, MORGANA, ASSASSIN);
            case 6 -> List.of(MERLIN, PERCIVAL, SERVANT, SERVANT, MORGANA, ASSASSIN);
            case 7 -> List.of(MERLIN, PERCIVAL, SERVANT, SERVANT, MORGANA, ASSASSIN, OBERON);
            case 8 -> List.of(MERLIN, PERCIVAL, SERVANT, SERVANT, SERVANT, MORGANA, ASSASSIN, MORDRED);
            case 9 -> List.of(MERLIN, PERCIVAL, SERVANT, SERVANT, SERVANT, SERVANT, MORGANA, ASSASSIN, MORDRED);
            case 10 -> List.of(MERLIN, PERCIVAL, SERVANT, SERVANT, SERVANT, SERVANT, MORGANA, ASSASSIN, MORDRED, OBERON);
            default -> throw new BusinessException("玩家数量必须在 5~10 之间");
        };
    }

    private static void checkPlayerCount(int playerCount) {
        if (playerCount < MIN_PLAYERS || playerCount > MAX_PLAYERS) {
            throw new BusinessException("玩家数量必须在 5~10 之间");
        }
    }
}
