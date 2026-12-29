package com.gansys.realtime;

import com.gansys.auth.SysAuthService;
import com.gansys.user.SysUser;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;

/**
 * STOMP 握手拦截器：从 sys 的 HttpOnly JWT cookie 解析当前用户，未登录直接拒绝握手。
 * 解析成功后把统一的 {@link SysPrincipal}（userId + username）放进 WebSocket attributes。
 */
public class SysJwtHandshakeInterceptor implements HandshakeInterceptor {

    private final SysAuthService sysAuthService;

    public SysJwtHandshakeInterceptor(SysAuthService sysAuthService) {
        this.sysAuthService = sysAuthService;
    }

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response,
                                   WebSocketHandler wsHandler, Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            return false;
        }
        SysUser user = sysAuthService.resolveToken(servletRequest.getServletRequest());
        if (user == null) {
            return false;
        }
        attributes.put(SysPrincipal.ATTRIBUTE, new SysPrincipal(user.getId(), user.getUsername()));
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response,
                               WebSocketHandler wsHandler, Exception exception) {
        // no-op
    }
}
