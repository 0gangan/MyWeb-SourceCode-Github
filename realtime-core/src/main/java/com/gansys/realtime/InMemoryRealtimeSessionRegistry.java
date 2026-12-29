package com.gansys.realtime;

import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 单机内存版连接注册表：监听 Spring STOMP 的 connected / disconnect 事件。
 *
 * <p>用 sessionId -> userId 兜底断开事件里拿不到 Principal 的情况，避免 map 泄漏。</p>
 */
public class InMemoryRealtimeSessionRegistry implements RealtimeSessionRegistry {

    private final ConcurrentMap<Long, Set<String>> sessionsByUser = new ConcurrentHashMap<>();
    private final ConcurrentMap<String, Long> userBySession = new ConcurrentHashMap<>();

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        Principal user = event.getUser();
        if (!(user instanceof SysPrincipal principal)) {
            return;
        }
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = accessor.getSessionId();
        if (sessionId == null || sessionId.isBlank()) {
            return;
        }
        userBySession.put(sessionId, principal.getUserId());
        sessionsByUser.compute(principal.getUserId(), (id, set) -> {
            Set<String> target = set != null ? set : ConcurrentHashMap.newKeySet();
            target.add(sessionId);
            return target;
        });
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        if (sessionId == null) {
            return;
        }
        Long userId = userBySession.remove(sessionId);
        if (userId == null) {
            Principal user = event.getUser();
            if (user instanceof SysPrincipal principal) {
                userId = principal.getUserId();
            }
        }
        if (userId == null) {
            return;
        }
        final Long uid = userId;
        sessionsByUser.computeIfPresent(uid, (id, set) -> {
            set.remove(sessionId);
            return set.isEmpty() ? null : set;
        });
    }

    @Override
    public Set<String> sessionIds(Long userId) {
        if (userId == null) {
            return Set.of();
        }
        Set<String> set = sessionsByUser.get(userId);
        return set == null ? Set.of() : Set.copyOf(set);
    }

    @Override
    public boolean isOnline(Long userId) {
        return userId != null && sessionsByUser.containsKey(userId);
    }

    @Override
    public int connectionCount(Long userId) {
        if (userId == null) {
            return 0;
        }
        Set<String> set = sessionsByUser.get(userId);
        return set == null ? 0 : set.size();
    }

    @Override
    public Set<Long> onlineUserIds() {
        return Set.copyOf(sessionsByUser.keySet());
    }
}
