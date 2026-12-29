package com.awalong.game;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 对局内单个座位上的玩家。
 */
@Data
@AllArgsConstructor
public class SeatPlayer {

    /** 座位号（0 起） */
    private int seat;

    private Long userId;

    private String nickname;

    private Role role;
}
