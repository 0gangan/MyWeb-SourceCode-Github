package com.ganlive.message;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ganlive.common.ApiException;
import com.ganlive.message.dto.MessageResponse;
import com.ganlive.message.entity.Message;
import com.ganlive.message.mapper.MessageMapper;
import com.ganlive.room.entity.Room;
import com.ganlive.room.mapper.RoomMapper;
import com.gansys.auth.SysAuthService;
import com.gansys.realtime.RealtimePublisher;
import com.gansys.user.SysUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 评论业务：历史查询 + 发言 + STOMP 广播（M5）。
 */
@Service
public class MessageService {

    /** 只展示最近三天的评论（滚动 72 小时，和写入时区一致：北京时间）。 */
    private static final int HISTORY_DAYS = 3;

    private final MessageMapper messageMapper;
    private final RoomMapper roomMapper;
    private final SysAuthService sysAuthService;
    private final RealtimePublisher realtimePublisher;

    public MessageService(MessageMapper messageMapper,
                          RoomMapper roomMapper,
                          SysAuthService sysAuthService,
                          RealtimePublisher realtimePublisher) {
        this.messageMapper = messageMapper;
        this.roomMapper = roomMapper;
        this.sysAuthService = sysAuthService;
        this.realtimePublisher = realtimePublisher;
    }

    /**
     * 历史消息：只取最近三天内的消息，按数据库内部 id 倒序取 limit 条，再反转成时间正序返回。
     * 翻页用前端的公开 messageId（before），内部再换成自增 id 比较，不把数字 id 暴露出去。
     */
    public List<MessageResponse> history(String slug, String before, int limit) {
        Room room = requireRoom(slug);
        int size = Math.min(Math.max(limit, 1), 100); // 最多 100 条，防止被一次拉爆
        LocalDateTime cutoff = LocalDateTime.now().minusDays(HISTORY_DAYS);

        LambdaQueryWrapper<Message> qw = new LambdaQueryWrapper<Message>()
                .eq(Message::getRoomId, room.getId())
                .ge(Message::getCreatedAt, cutoff);
        if (before != null && !before.isBlank()) {
            Message cursor = messageMapper.selectOne(new LambdaQueryWrapper<Message>()
                    .eq(Message::getPublicId, before.trim())
                    .eq(Message::getRoomId, room.getId()));
            if (cursor == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "before 参数无效");
            }
            qw.lt(Message::getId, cursor.getId());
        }
        qw.orderByDesc(Message::getId).last("LIMIT " + size);

        List<Message> rows = messageMapper.selectList(qw);
        Collections.reverse(rows);

        // 同一个用户的用户名只查一次
        Map<Long, SysUser> userCache = new HashMap<>();
        List<MessageResponse> out = new ArrayList<>(rows.size());
        for (Message m : rows) {
            SysUser u = userCache.computeIfAbsent(m.getUserId(), id -> sysAuthService.findById(id).orElse(null));
            out.add(MessageResponse.from(m, u));
        }
        return out;
    }

    /**
     * 发言：存库后广播到 /topic/rooms/{slug}，所有订阅了该房间的 WebSocket 客户端都会收到。
     *
     * @param userId 当前登录用户 id（REST 来自 Security principal，STOMP 来自 SysPrincipal）
     */
    public MessageResponse send(String slug, String content, Long userId) {
        Room room = requireRoom(slug);
        // 发送前从用户目录取最新资料（改名后旧 JWT 里的 username claim 可能还是旧值）
        SysUser user = sysAuthService.findById(userId).orElse(null);
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "未登录");
        }

        // STOMP 路径不一定过 @Valid，这里统一校验一遍
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "评论不能为空");
        }
        if (text.length() > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "评论最长 500 字");
        }

        Message m = new Message();
        m.setPublicId(UUID.randomUUID().toString().replace("-", ""));
        m.setRoomId(room.getId());
        m.setUserId(user.getId());
        m.setContent(text);
        m.setCreatedAt(LocalDateTime.now());
        messageMapper.insert(m);

        MessageResponse resp = MessageResponse.from(m, user);
        realtimePublisher.send("/topic/rooms/" + room.getSlug(), resp);
        return resp;
    }

    private Room requireRoom(String slug) {
        Room room = roomMapper.selectOne(new LambdaQueryWrapper<Room>().eq(Room::getSlug, slug));
        if (room == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "房间不存在");
        }
        return room;
    }
}
