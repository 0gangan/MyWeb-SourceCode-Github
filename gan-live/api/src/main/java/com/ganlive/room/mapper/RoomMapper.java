package com.ganlive.room.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ganlive.room.entity.Room;
import org.apache.ibatis.annotations.Mapper;

/**
 * rooms 表的 MyBatis-Plus mapper。
 */
@Mapper
public interface RoomMapper extends BaseMapper<Room> {
}
