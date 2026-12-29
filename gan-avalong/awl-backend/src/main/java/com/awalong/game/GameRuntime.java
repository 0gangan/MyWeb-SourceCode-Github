package com.awalong.game;

import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 对局运行时状态（内存态，高频操作不落库，仅结算时持久化）。
 *
 * <p>所有修改操作必须在 {@code synchronized(runtime)} 内进行。</p>
 */
@Getter
@Setter
public class GameRuntime {

    private Long gameId;

    private Long roomId;

    private String roomCode;

    /** 按座位号排序的玩家列表（index 与 seat 一致） */
    private List<SeatPlayer> players;

    private GamePhase phase;

    /** 当前轮次（0 基，取值 0~4） */
    private int round;

    private int goodWins;

    private int evilWins;

    /** 当前队长座位 */
    private int leaderSeat;

    /** 本轮连续提案被否决次数 */
    private int proposalFailedCount;

    /** 当前提名的队员座位列表 */
    private List<Integer> currentTeam = new ArrayList<>();

    /** 名单投票：seat -> 是否同意 */
    private Map<Integer, Boolean> teamVotes = new LinkedHashMap<>();

    /** 任务投票：seat -> 是否成功 */
    private Map<Integer, Boolean> questVotes = new LinkedHashMap<>();

    /** 各轮任务结果：true 成功 / false 失败（未到轮次为 null） */
    private final List<Boolean> questResults = new ArrayList<>(Collections.nCopies(GameRule.ROUNDS, null));

    /** 已完成轮次的历史记录（谁上车、成功/失败票数） */
    private final List<QuestRecord> questHistory = new ArrayList<>();

    /** 结果 good/evil */
    private String winner;

    public GameRuntime(Long gameId, Long roomId, String roomCode, List<SeatPlayer> players) {
        this.gameId = gameId;
        this.roomId = roomId;
        this.roomCode = roomCode;
        this.players = players;
        this.phase = GamePhase.NIGHT;
    }
}
