package com.awalong.dto;

import lombok.Data;

/**
 * 玩家视图。
 */
@Data
public class PlayerVO {

    private Long userId;

    private String nickname;

    /** 座位号（0 起） */
    private Integer seat;

    /** 身份角色（仅在结算/本人视角时填充） */
    private String role;

    /** 阵营 good/evil */
    private String faction;
}
