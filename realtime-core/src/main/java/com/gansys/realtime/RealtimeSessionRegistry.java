package com.gansys.realtime;

import java.util.Set;

/**
 * 实时连接注册表：userId ↔ 当前打开的 STOMP session 集合。
 *
 * <p>当前是单机内存实现，供在线状态、多端推送等使用；以后多实例时换 Redis 实现即可。</p>
 */
public interface RealtimeSessionRegistry {

    /** 该用户当前的所有 sessionId（只读副本）。 */
    Set<String> sessionIds(Long userId);

    boolean isOnline(Long userId);

    int connectionCount(Long userId);

    /** 当前至少有一个连接的用户 id。 */
    Set<Long> onlineUserIds();
}
