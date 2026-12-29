package com.ganxiangqi.dto;

/**
 * 待回应的悔棋申请。撤销的是申请人最近一次走棋（若对方已应招，会一并撤回对方随后的一步）。
 *
 * @param undoPlies 同意后实际撤回的半回合数：1（仅申请人刚走的一步）或 2（含对方随后的应招）
 */
public record UndoRequestVO(
        Long userId,
        String nickname,
        String side,
        int undoPlies
) {
}
