package com.awalong.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 对局历史记录表（每人一条）。
 */
@Data
@TableName("avalon_game_history")
public class GameHistory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long gameId;

    private Long userId;

    /** 该玩家身份 */
    private String role;

    /** 该玩家阵营 */
    private String faction;

    /** 该阵营胜负 win/lose */
    private String result;

    /** 是否刺杀梅林成功 1/0 */
    private Integer assassinKilledMerlin;

    private LocalDateTime createdAt;
}
