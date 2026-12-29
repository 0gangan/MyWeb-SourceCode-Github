package com.awalong.ws.message;

import lombok.Data;

/**
 * 任务执行投票（入站）。
 */
@Data
public class QuestVoteRequest {

    /** 队员座位 */
    private Integer seat;

    /** 是否投成功票 */
    private Boolean success;
}
