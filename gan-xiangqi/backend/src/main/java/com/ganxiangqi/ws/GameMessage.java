package com.ganxiangqi.ws;

/**
 * 出站消息通用封装。data 为具体业务载荷。
 */
public record GameMessage(String type, Long gameId, String roomCode, Object data) {
}
