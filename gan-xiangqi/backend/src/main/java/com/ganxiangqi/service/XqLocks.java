package com.ganxiangqi.service;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 每个房间一把锁。加入/离开、开局、落子、认输都串行执行，
 * 防止同一房间的并发请求把状态改乱（例如双方同时落子）。
 */
@Component
public class XqLocks {

    private final ConcurrentHashMap<Long, Object> roomLocks = new ConcurrentHashMap<>();

    public Object forRoom(Long roomId) {
        return roomLocks.computeIfAbsent(roomId, key -> new Object());
    }
}
