package com.gansys.user;

import lombok.Getter;
import lombok.Setter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * sys 统一用户模型：业务后端只从 JWT claims 构造它，不在本地保存密码。
 *
 * <p>同时实现 Spring Security 的 UserDetails，方便在过滤器里直接作为 principal 使用；
 * 注意：不要把这个对象直接序列化给前端（含 passwordHash）。</p>
 *
 */
@Getter
@Setter
public class SysUser implements UserDetails {

    private Long id;

    private String username;

    private String passwordHash;

    private String avatar;
    private String role;

    private LocalDateTime createdAt;

    @Override
    public String getPassword() {
        return passwordHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String r = (role == null || role.isBlank()) ? "USER" : role;
        return List.of(new SimpleGrantedAuthority("ROLE_" + r));
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
