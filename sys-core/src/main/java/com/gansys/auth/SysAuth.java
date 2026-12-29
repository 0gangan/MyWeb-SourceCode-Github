package com.gansys.auth;

import com.gansys.user.SysUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 从当前请求取 sys 用户的小工具（同时兼容 request attribute 与 Spring Security context）。
 */
public final class SysAuth {

    public static final String USER_ATTRIBUTE = SysAuth.class.getName() + ".currentUser";

    private SysAuth() {
    }

    public static SysUser currentUser(HttpServletRequest request) {
        if (request != null) {
            Object attr = request.getAttribute(USER_ATTRIBUTE);
            if (attr instanceof SysUser user) {
                return user;
            }
        }
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof SysUser user) {
            return user;
        }
        return null;
    }
}
