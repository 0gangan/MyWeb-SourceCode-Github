package com.gansys.auth;

import com.gansys.user.SysUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT 认证过滤器：从 cookie 读取 sys token，校验后把 SysUser 设为当前请求用户。
 *
 * <p>ganlive：注册进 Spring Security 过滤器链（在 UsernamePasswordAuthenticationFilter 之前）。
 * avalon：以普通 servlet filter 方式注册即可（本类同时写入 request attribute 与 SecurityContext）。</p>
 */
public class SysJwtAuthFilter extends OncePerRequestFilter {

    private final SysAuthService authService;

    public SysJwtAuthFilter(SysAuthService authService) {
        this.authService = authService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                SysUser user = authService.resolveToken(request);
                if (user != null) {
                    UsernamePasswordAuthenticationToken authentication =
                            UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
                    SecurityContext context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(authentication);
                    SecurityContextHolder.setContext(context);
                    request.setAttribute(SysAuth.USER_ATTRIBUTE, user);
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
