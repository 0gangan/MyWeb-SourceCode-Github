package com.awalong.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 房间表。
 */
@Data
@TableName("avalon_room")
public class Room {

    /** 房间状态：等待中 */
    public static final int STATUS_WAITING = 0;
    /** 房间状态：游戏中 */
    public static final int STATUS_PLAYING = 1;
    /** 房间状态：已结束 */
    public static final int STATUS_FINISHED = 2;

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 6 位房间码（唯一） */
    private String roomCode;

    /** 房主 userId */
    private Long hostId;

    /** 0 等待 1 游戏中 2 已结束 */
    private Integer status;

    /** 当前人数 */
    private Integer playerCount;

    /** 最大人数（5~10） */
    private Integer maxPlayers;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
