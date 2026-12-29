package com.ganlive.message.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ganlive.message.entity.Message;
import org.apache.ibatis.annotations.Mapper;

/**
 * messages 表的 MyBatis-Plus mapper。
 */
@Mapper
public interface MessageMapper extends BaseMapper<Message> {
}
