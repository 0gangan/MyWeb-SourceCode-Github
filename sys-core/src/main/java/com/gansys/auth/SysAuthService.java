package com.gansys.auth;

import com.gansys.config.SysProperties;
import com.gansys.user.SysDirectory;
import com.gansys.user.SysUser;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 业务后端使用的 sys 核心服务：只验签 JWT、管理 cookie、解析当前用户。
 *
 * <p>用户库和账号操作属于独立 sys-server；这里不再读数据库，也不再提供 authenticate/createUser。
 * 姓名/头像等展示信息由 {@link SysDirectory} 按需查询。</p>
 */
public class SysAuthService {

    private final SysDirectory directory;
    private final SysJwtService jwtService;
    private final SysProperties properties;

    public SysAuthService(SysDirectory directory, SysJwtService jwtService, SysProperties properties) {
        this.directory = directory;
        this.jwtService = jwtService;
        this.properties = properties;
    }

    // ==================== 目录（兼容业务调用，实际走 sys-server） ====================

    public Optional<SysUser> findById(Long id) {
        return directory.findById(id);
    }

    public Optional<SysUser> findByUsername(String username) {
        return directory.findByUsername(username);
    }

    public String username(Long userId) {
        if (userId == null) {
            return null;
        }
        return directory.findById(userId).map(SysUser::getUsername).orElse(null);
    }

    public Map<Long, String> usernames(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return directory.findByIds(ids).stream()
                .collect(Collectors.toMap(SysUser::getId, SysUser::getUsername, (a, b) -> a));
    }

    // ==================== JWT / cookie ====================

    public String issueToken(SysUser user) {
        return jwtService.issue(user);
    }

    public void writeAuthCookie(HttpServletResponse response, String token) {
        SysProperties.Jwt jwt = properties.getJwt();
        ResponseCookie cookie = ResponseCookie.from(jwt.getCookieName(), token)
                .httpOnly(true)
                .secure(jwt.isCookieSecure())
                .path("/")
                .maxAge(Duration.ofSeconds(jwtService.getTtlSeconds()))
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    public void clearAuthCookie(HttpServletResponse response) {
        SysProperties.Jwt jwt = properties.getJwt();
        ResponseCookie cookie = ResponseCookie.from(jwt.getCookieName(), "")
                .httpOnly(true)
                .secure(jwt.isCookieSecure())
                .path("/")
                .maxAge(Duration.ZERO)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    /**
     * 从请求 cookie 读取并验签 JWT，返回 claims；没有/过期/签名不对返回 empty。
     * 这里不查库（业务后端已不再连用户表）。
     */
    public Optional<SysJwtService.Claims> resolveClaims(HttpServletRequest request) {
        String token = readToken(request);
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return jwtService.parse(token);
    }

    /** 无状态解析当前登录用户：只校验 JWT 签名/有效期，用 claims 构造 principal，不访问数据库 */
    public SysUser resolveToken(HttpServletRequest request) {
        return resolveClaims(request).map(this::fromClaims).orElse(null);
    }

    /** 当前登录用户；未登录时抛 SysUnauthenticatedException */
    public SysUser currentUser(HttpServletRequest request) {
        SysUser user = SysAuth.currentUser(request);
        if (user == null) {
            user = resolveToken(request);
        }
        if (user == null) {
            throw new SysUnauthenticatedException("未登录");
        }
        return user;
    }

    private SysUser fromClaims(SysJwtService.Claims claims) {
        if (claims.getUserId() == null || claims.getUsername() == null || claims.getUsername().isBlank()) {
            return null;
        }
        SysUser user = new SysUser();
        user.setId(claims.getUserId());
        user.setUsername(claims.getUsername());
        user.setRole(claims.getRole() == null || claims.getRole().isBlank() ? "USER" : claims.getRole());
        return user;
    }

    private String readToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        String name = properties.getJwt().getCookieName();
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
