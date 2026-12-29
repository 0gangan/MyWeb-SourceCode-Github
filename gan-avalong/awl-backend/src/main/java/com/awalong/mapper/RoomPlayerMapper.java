package com.awalong.mapper;

import com.awalong.entity.RoomPlayer;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 房间-玩家关联持久层。
 */
@Mapper
public interface RoomPlayerMapper extends BaseMapper<RoomPlayer> {
}
