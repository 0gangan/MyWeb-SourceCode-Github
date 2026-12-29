package com.gansys.realtime;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.security.Principal;

/**
 * 统一的 WebSocket / STOMP 登录主体。
 *
 * <p>{@link #getName()} 固定返回 userId 字符串：Spring 的
 * {@code convertAndSendToUser(userId, ...)} 与浏览器订阅的 {@code /user/...} 都按 Principal 名路由，
 * 这样各业务可以用同一个 userId 做定向推送。</p>
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SysPrincipal implements Principal {

    /** 握手阶段放进 WebSocket attributes 的 key。 */
    public static final String ATTRIBUTE = SysPrincipal.class.getName();

    private Long userId;
    private String username;

    @Override
    public String getName() {
        return String.valueOf(userId);
    }
}
