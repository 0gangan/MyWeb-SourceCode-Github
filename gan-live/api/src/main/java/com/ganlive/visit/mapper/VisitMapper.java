package com.ganlive.visit.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 访问记录只写入口（API 侧不做读取；统计由本地管理端直接聚合）。
 */
@Mapper
public interface VisitMapper {

    @Insert("""
            INSERT INTO visit_events
                (visitor_id, user_id, path, title, referrer, ip, device_type, os, browser, user_agent)
            VALUES
                (#{visitorId}, #{userId,jdbcType=BIGINT}, #{path}, #{title}, #{referrer},
                 #{ip}, #{deviceType}, #{os}, #{browser}, #{userAgent})
            """)
    int insert(@Param("visitorId") String visitorId,
               @Param("userId") Long userId,
               @Param("path") String path,
               @Param("title") String title,
               @Param("referrer") String referrer,
               @Param("ip") String ip,
               @Param("deviceType") String deviceType,
               @Param("os") String os,
               @Param("browser") String browser,
               @Param("userAgent") String userAgent);
}
