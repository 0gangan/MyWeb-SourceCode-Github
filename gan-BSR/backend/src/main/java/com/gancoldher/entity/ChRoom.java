package com.gancoldher.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 牌局房间。完整权威状态以 JSON 保存在 state_json，服务重启后可直接恢复。
 */
@Data
@TableName("ch_room")
public class ChRoom {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String roomCode;

    private Long hostId;

    private String status;

    private String stateJson;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
