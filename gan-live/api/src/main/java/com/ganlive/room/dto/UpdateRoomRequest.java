package com.ganlive.room.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改房间请求体（PATCH /api/rooms/{slug}）。
 * 字段可为 null，表示不改那一项。
 */
@Data
public class UpdateRoomRequest {

    @Size(max = 128, message = "标题最长 128 字")
    private String title;

    @Size(max = 500, message = "简介最长 500 字")
    private String description;
}
