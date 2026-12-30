package com.gansys.server.user;

import com.gansys.auth.SysUserView;
import com.gansys.user.SysUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 用户库中的一行。含 password_hash，只允许留在 sys-server 内部。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserRow {
    private long id;
    private String username;
    private String passwordHash;
    private boolean hasAvatar;
    private long avatarVersion;
    private String role;
    private LocalDateTime createdAt;

    /** 有头像时返回带版本号的公开读取地址；没有头像返回 null，前端回退到蓝底首字母。 */
    public String avatarUrl() {
        return hasAvatar ? "/api/sys/avatar/" + id + "?v=" + avatarVersion : null;
    }

    public SysUser toSysUser() {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash(passwordHash);
        user.setAvatar(avatarUrl());
        user.setRole(role);
        user.setCreatedAt(createdAt);
        return user;
    }

    public SysUserView toView() {
        return SysUserView.from(toSysUser());
    }
}
