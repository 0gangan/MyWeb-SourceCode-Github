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
    private String avatar;
    private String role;
    private LocalDateTime createdAt;

    public SysUser toSysUser() {
        SysUser user = new SysUser();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash(passwordHash);
        user.setAvatar(avatar);
        user.setRole(role);
        user.setCreatedAt(createdAt);
        return user;
    }

    public SysUserView toView() {
        return SysUserView.from(toSysUser());
    }
}
