package com.gansys.auth;

import com.gansys.user.SysUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 返回给前端的共享用户视图（含 id，不含密码 hash）。
 * 字段与 ganlive 原 UserResponse 保持一致，方便前端无感迁移。
 * 注意：id 是 avalon 判断房主/本人座位/语音身份的必需字段，不要移除。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SysUserView {
    private Long id;
    private String username;
    private String avatar;
    private String role;
    private LocalDateTime createdAt;

    public static SysUserView from(SysUser u) {
        return new SysUserView(u.getId(), u.getUsername(), u.getAvatar(), u.getRole(), u.getCreatedAt());
    }
}
