package com.gansys.realtime;

import org.springframework.http.server.ServerHttpRequest;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.util.Map;

/**
 * 握手处理器：把 {@link SysJwtHandshakeInterceptor} 放进 attributes 的
 * {@link SysPrincipal} 作为 STOMP 会话的 Principal。
 *
 * <p>getName() = userId，所以 Spring 的 /user 目的地和
 * {@code convertAndSendToUser(userId, ...)} 能直接按 sys userId 路由。</p>
 */
public class SysPrincipalHandshakeHandler extends DefaultHandshakeHandler {

    @Override
    protected Principal determineUser(ServerHttpRequest request, WebSocketHandler wsHandler,
                                      Map<String, Object> attributes) {
        Object value = attributes.get(SysPrincipal.ATTRIBUTE);
        if (value instanceof Principal principal) {
            return principal;
        }
        return super.determineUser(request, wsHandler, attributes);
    }
}
