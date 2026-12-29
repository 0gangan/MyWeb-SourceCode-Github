package com.ganxiangqi.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * xq_move 表（MyBatis-Plus 实体，棋谱只插入与查询）。
 */
@Data
@TableName("xq_move")
public class XqMove {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long gameId;

    private Integer moveNo;

    private Long userId;

    private String side;

    private String piece;

    private String captured;

    private Integer fromRow;

    private Integer fromCol;

    private Integer toRow;

    private Integer toCol;

    private String notation;

    private String fenAfter;

    private LocalDateTime createdAt;
}
