package com.ganxiangqi.ai;

/**
 * 落子事务完成后发布：若轮到 AI，约定其在异步线程中思考并落子。
 *
 * @param expectedMoveCount 触发这次思考的已落子数；过期结果会被 GameService 丢弃
 */
public record AiTurnEvent(Long gameId, int expectedMoveCount, Long aiUserId) {
}
