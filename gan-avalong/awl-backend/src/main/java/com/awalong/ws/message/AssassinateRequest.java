package com.awalong.ws.message;

import lombok.Data;

/**
 * 刺客刺杀目标（入站）。
 */
@Data
public class AssassinateRequest {

    /** 刺客座位 */
    private Integer seat;

    /** 刺杀目标座位 */
    private Integer targetSeat;
}
