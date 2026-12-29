package com.ganlive.message.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 发言请求体。
 * 既可以 POST /api/rooms/{slug}/messages，也可以通过 STOMP 发到 /app/rooms/{slug}/messages。
 */
@Data
public class SendMessageRequest {

    @NotBlank(message = "评论不能为空")
    @Size(max = 500, message = "评论最长 500 字")
    private String content;
}
