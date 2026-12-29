package com.ganxiangqi.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * xq_room 表（MyBatis-Plus 实体）。
 *
 * <p>可空字段（blackUserId / gameId）的 updateStrategy 设为 ALWAYS，
 * 这样 updateById 也能把它们改回 null（比如黑方离开、房主转移时清空黑方座位）。</p>
 */
@Data
@TableName("xq_room")
public class XqRoom {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String roomCode;

    private Long hostId;

    private Long redUserId;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long blackUserId;

    private Integer status;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private Long gameId;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
