package com.awalong.mapper;

import com.awalong.entity.GameHistory;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 对局历史持久层。
 */
@Mapper
public interface GameHistoryMapper extends BaseMapper<GameHistory> {
}
