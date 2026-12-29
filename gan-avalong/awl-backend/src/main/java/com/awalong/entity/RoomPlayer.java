package com.awalong.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 房间-玩家关联表。
 */
@Data
@TableName("avalon_room_player")
public class RoomPlayer {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long roomId;

    private Long userId;

    /** 座位号（0 起） */
    private Integer seat;

    /** 身份角色（开局后写入，如 MERLIN） */
    private String role;

    /** 阵营 good/evil */
    private String faction;

    private LocalDateTime createdAt;
}
