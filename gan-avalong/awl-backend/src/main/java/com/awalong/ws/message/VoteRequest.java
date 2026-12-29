package com.awalong.ws.message;

import lombok.Data;

/**
 * 名单投票（入站）。
 */
@Data
public class VoteRequest {

    /** 投票人座位 */
    private Integer seat;

    /** 是否同意该名单 */
    private Boolean approve;
}
