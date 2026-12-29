package com.ganlive.message.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * messages 表实体（V1__init.sql 已建）。
 */
@Data
@TableName("messages")
public class Message {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 对外公开的随机 ID（32 位 hex），不把数据库自增 id 暴露给前端 */
    private String publicId;

    private Long roomId;

    private Long userId;

    private String content;

    private LocalDateTime createdAt;
}
