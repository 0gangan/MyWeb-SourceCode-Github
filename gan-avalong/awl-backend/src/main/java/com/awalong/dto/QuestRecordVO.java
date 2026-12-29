package com.awalong.dto;

import lombok.Data;

import java.util.List;

/**
 * 一轮任务的历史视图（供前端展示）。
 */
@Data
public class QuestRecordVO {

    /** 轮次（1 基，1~5） */
    private Integer round;

    /** 上车玩家座位列表 */
    private List<Integer> seats;

    /** 成功票数 */
    private Integer successCount;

    /** 失败票数 */
    private Integer failCount;

    /** 任务是否成功 */
    private Boolean success;
}
