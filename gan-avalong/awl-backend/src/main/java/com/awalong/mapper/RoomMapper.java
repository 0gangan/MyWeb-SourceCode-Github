package com.awalong.mapper;

import com.awalong.entity.Room;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 房间持久层。
 */
@Mapper
public interface RoomMapper extends BaseMapper<Room> {
}
