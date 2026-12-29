package com.awalong.mapper;

import com.awalong.entity.Game;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 对局持久层。
 */
@Mapper
public interface GameMapper extends BaseMapper<Game> {
}
