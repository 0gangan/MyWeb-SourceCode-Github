package com.ganlive.room.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 创建房间请求体（POST /api/rooms）。
 * slug 可不传，服务端自动生成 room-xxxxxxxx。
 */
@Data
public class CreateRoomRequest {

    @NotBlank(message = "标题不能为空")
    @Size(max = 128, message = "标题最长 128 字")
    private String title;

    @Size(max = 500, message = "简介最长 500 字")
    private String description;

    // 可选；必须是小写字母/数字/短横线（因为要直接当 URL / mediamtx path / RTMP 流名）
    @Pattern(regexp = "^[a-z0-9][a-z0-9-]{2,62}$",
                message = "slug 需为 3-63 位小写字母/数字/短横线，且以字母或数字开头")
    private String slug;
}
