package com.ganlive.room.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * rooms 表实体。
 * slug 同时是：房间 URL、mediamtx path、RTMP 流名；stream_key 是 OBS 推流口令（仅房主可见）。
 */
@Data
@TableName("rooms")
public class Room {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String slug;

    private String title;

    private String description;

    private Long ownerId;

    private String streamKey;

    /** OFFLINE / LIVE（LIVE 由 M4 的推流回调维护） */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
