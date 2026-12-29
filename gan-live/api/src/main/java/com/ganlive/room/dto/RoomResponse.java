package com.ganlive.room.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 房间返回结构。
 * streamKey 只在房主查看详情时返回；列表里恒为 null。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class RoomResponse {
    private String slug;
    private String title;
    private String description;
    private String ownerUsername;
    private String status;
    private boolean ownedByMe;
    private String streamKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
