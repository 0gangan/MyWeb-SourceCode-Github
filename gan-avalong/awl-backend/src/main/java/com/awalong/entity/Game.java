package com.awalong.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对局表。
 */
@Data
@TableName("avalon_game")
public class Game {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long roomId;

    /** 当前阶段（状态机）：WAITING/NIGHT/PROPOSE/TEAM_VOTE/QUEST/ASSASSIN/FINISHED */
    private String phase;

    /** 当前轮次（1~5） */
    private Integer roundNo;

    /** 好人成功次数 */
    private Integer goodWins;

    /** 坏人失败次数 */
    private Integer evilWins;

    /** 当前队长座位 */
    private Integer leaderSeat;

    /** 结果 good/evil（结束填写） */
    private String winner;

    private LocalDateTime createdAt;

    private LocalDateTime endedAt;
}
