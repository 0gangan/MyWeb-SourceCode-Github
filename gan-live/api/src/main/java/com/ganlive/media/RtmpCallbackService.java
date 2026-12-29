package com.ganlive.media;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ganlive.common.ApiException;
import com.ganlive.room.entity.Room;
import com.ganlive.room.mapper.RoomMapper;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;

/**
 * nginx-rtmp 推流回调业务（M4）。
 *
 * <p>流名约定：{@code <slug>__<stream_key>}，OBS 里“服务器”填 RTMP app 地址，“串流密钥”填这个。</p>
 *
 * <ul>
 *   <li>on_publish：校验房间 + stream_key + 并发上限（<= 5 路），通过后置 LIVE</li>
 *   <li>on_publish_done：置回 OFFLINE</li>
 * </ul>
 */
@Service
public class RtmpCallbackService {

    /** 全站最多同时直播的房间数（M0 实测 5 路资源 OK） */
    public static final int MAX_LIVE_ROOMS = 5;

    private final RoomMapper roomMapper;

    public RtmpCallbackService(RoomMapper roomMapper) {
        this.roomMapper = roomMapper;
    }

    /**
     * on_publish：抛 ApiException 会被全局异常处理器转成 4xx，
     * nginx-rtmp 看到非 2xx 就拒绝这次推流。
     */
    @Transactional
    public synchronized void onPublish(String name) {
        StreamName n = parse(name);
        Room room = roomMapper.selectOne(new LambdaQueryWrapper<Room>().eq(Room::getSlug, n.getSlug()));
        if (room == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "房间不存在");
        }
        // 常量时间比较，避免按字节提前返回带来的时序差异（虽然只是自用）
        if (n.getKey().isEmpty() || !MessageDigest.isEqual(
                room.getStreamKey().getBytes(StandardCharsets.UTF_8),
                n.getKey().getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "stream_key 不正确");
        }

        // 每房间只允许一路：已经在直播中就直接拒绝新的推流，
        // 避免旧连接的 on_publish_done 晚到、把新推流的状态打回 OFFLINE 的竞态。
        if ("LIVE".equals(room.getStatus())) {
            throw new ApiException(HttpStatus.CONFLICT, "该房间正在直播中，请稍后再试");
        }

        Long liveCount = roomMapper.selectCount(
                new LambdaQueryWrapper<Room>().eq(Room::getStatus, "LIVE"));
        if (liveCount != null && liveCount >= MAX_LIVE_ROOMS) {
            throw new ApiException(HttpStatus.CONFLICT,
                    "已达到 " + MAX_LIVE_ROOMS + " 路直播上限");
        }

        room.setStatus("LIVE");
        room.setUpdatedAt(LocalDateTime.now());
        roomMapper.updateById(room);
    }

    /**
     * on_publish_done：推流结束（或异常断开）后把房间置回 OFFLINE。
     * 非法/找不到流名时静默忽略，不给 nginx-rtmp 添乱。
     */
    @Transactional
    public void onPublishDone(String name) {
        StreamName n;
        try {
            n = parse(name);
        } catch (ApiException e) {
            return;
        }
        Room room = roomMapper.selectOne(new LambdaQueryWrapper<Room>().eq(Room::getSlug, n.getSlug()));
        if (room == null || !"LIVE".equals(room.getStatus())) {
            return;
        }
        room.setStatus("OFFLINE");
        room.setUpdatedAt(LocalDateTime.now());
        roomMapper.updateById(room);
    }

    /** 把 <slug>__<stream_key> 拆开；不合法就抛 403 */
    private StreamName parse(String name) {
        if (name == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "stream name 为空");
        }
        int i = name.indexOf("__");
        if (i <= 0 || i + 2 >= name.length()) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "stream name 格式不对（应为 <slug>__<stream_key>）");
        }
        return new StreamName(name.substring(0, i), name.substring(i + 2));
    }

    @Data
    @AllArgsConstructor
    private static class StreamName {
        private String slug;
        private String key;
    }
}
