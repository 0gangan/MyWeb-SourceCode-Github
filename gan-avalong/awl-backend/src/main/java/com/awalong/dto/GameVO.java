package com.awalong.dto;

import lombok.Data;

import java.util.List;

/**
 * 对局详情视图（房间内公共视角，不泄露身份）。
 */
@Data
public class GameVO {

    private Long gameId;

    private Long roomId;

    private String phase;

    /** 当前轮次（1~5） */
    private Integer roundNo;

    private Integer goodWins;

    private Integer evilWins;

    /** 当前队长座位 */
    private Integer leaderSeat;

    /** 当前提名的队员座位列表 */
    private List<Integer> currentTeam;

    /** 结果 good/evil（结束填写） */
    private String winner;

    private List<PlayerVO> players;

    /** 各轮任务结果：true 成功 / false 失败（未到轮次为空） */
    private List<Boolean> questResults;

    /** 已完成轮次的历史记录（谁上车、成功/失败票数） */
    private List<QuestRecordVO> questHistory;
}
