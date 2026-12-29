package com.awalong.ws.message;

import lombok.Data;

import java.util.List;

/**
 * 队长提名队员（入站）。
 */
@Data
public class ProposeRequest {

    /** 队长座位 */
    private Integer seat;

    /** 被提名队员座位列表 */
    private List<Integer> playerSeats;
}
