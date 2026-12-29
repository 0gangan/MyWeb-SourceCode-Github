package com.awalong.game;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 一轮任务的历史记录（用于界面展示谁上了车、成功/失败票数）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuestRecord {

    /** 轮次（1 基，1~5） */
    private int round;

    /** 上车玩家座位列表 */
    private List<Integer> seats;

    /** 成功票数 */
    private int successCount;

    /** 失败票数 */
    private int failCount;

    /** 任务是否成功 */
    private boolean success;
}
