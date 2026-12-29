package com.ganxiangqi.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * xq_game 表（MyBatis-Plus 实体）。
 *
 * <p>可空字段的 updateStrategy = ALWAYS，保证 updateById 能清空
 * resultReason / winnerUserId / last_* / endedAt（未结束的棋局走子后这些是 null）。</p>
 */
@Data
@TableName("xq_game")
public class XqGame {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long roomId;

    private Long redUserId;

    private Long blackUserId;

    private String boardFen;

    private String sideToMove;

    private String status;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String resultReason;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long winnerUserId;

    private Integer moveCount;

    private Integer noCapturePlies;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer lastFromRow;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer lastFromCol;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer lastToRow;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Integer lastToCol;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDateTime endedAt;

    /** 待回应的悔棋申请：申请人的 userId；null 表示没有申请（清空时必须写回 null）。 */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long undoRequestUserId;
}
