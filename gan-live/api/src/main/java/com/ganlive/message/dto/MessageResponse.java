package com.ganlive.message.dto;

import com.ganlive.message.entity.Message;
import com.gansys.user.SysUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 评论返回结构（REST 和 WebSocket 推送共用同一个 JSON）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageResponse {
    private String messageId;
    private String username;
    private String content;
    private LocalDateTime createdAt;

    public static MessageResponse from(Message m, SysUser u) {
        return new MessageResponse(
                m.getPublicId(),
                u != null ? u.getUsername() : null,
                m.getContent(),
                m.getCreatedAt()
        );
    }
}
