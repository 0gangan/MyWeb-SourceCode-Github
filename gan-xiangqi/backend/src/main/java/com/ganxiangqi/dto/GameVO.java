package com.ganxiangqi.dto;

import java.util.List;

/**
 * 中国象棋对局详情（公开局面 + 合法走法 + 棋谱）。
 */
public record GameVO(
        Long gameId,
        Long roomId,
        String roomCode,
        String status,
        String sideToMove,
        List<String> board,
        XqPlayerVO redPlayer,
        XqPlayerVO blackPlayer,
        String winnerSide,
        Long winnerUserId,
        String resultReason,
        boolean inCheck,
        int moveCount,
        int noCapturePlies,
        MoveVO lastMove,
        List<MoveVO> moves,
        List<LegalMoveVO> legalMoves,
        UndoRequestVO undoRequest
) {
}
