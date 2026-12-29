package com.ganlive.room;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.ganlive.common.ApiException;
import com.ganlive.room.dto.CreateRoomRequest;
import com.ganlive.room.dto.RoomResponse;
import com.ganlive.room.dto.UpdateRoomRequest;
import com.ganlive.room.entity.Room;
import com.ganlive.room.mapper.RoomMapper;
import com.gansys.auth.SysAuthService;
import com.gansys.user.SysUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 房间业务层：CRUD、房主权限、stream_key 轮换。
 */
@Service
public class RoomService {

    private final RoomMapper roomMapper;
    private final SysAuthService sysAuthService;

    public RoomService(RoomMapper roomMapper, SysAuthService sysAuthService) {
        this.roomMapper = roomMapper;
        this.sysAuthService = sysAuthService;
    }

    /** 房间列表（任何登录用户都能看；列表里绝不返回 stream_key） */
    public List<RoomResponse> list(SysUser viewer) {
        List<Room> rooms = roomMapper.selectList(
                new LambdaQueryWrapper<Room>().orderByDesc(Room::getCreatedAt));
        List<RoomResponse> out = new ArrayList<>(rooms.size());
        for (Room r : rooms) {
            SysUser owner = sysAuthService.findById(r.getOwnerId()).orElse(null);
            boolean mine = viewer != null && viewer.getId().equals(r.getOwnerId());
            // includeKey=false：列表里不带 stream_key
            out.add(toResponse(r, owner, mine, false));
        }
        return out;
    }

    /** 房间详情：房主能看到 stream_key，其他人看不到 */
    public RoomResponse detail(String slug, SysUser viewer) {
        Room r = requireRoom(slug);
        SysUser owner = sysAuthService.findById(r.getOwnerId()).orElse(null);
        boolean mine = viewer != null && viewer.getId().equals(r.getOwnerId());
        return toResponse(r, owner, mine, true);
    }

    /** 创建房间：owner = 当前用户；slug 可指定也可自动生成。每人只能有一个直播间。 */
    @Transactional
    public RoomResponse create(CreateRoomRequest req, SysUser owner) {
        Long ownedCount = roomMapper.selectCount(
                new LambdaQueryWrapper<Room>().eq(Room::getOwnerId, owner.getId()));
        if (ownedCount != null && ownedCount > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "每个人只能创建一个直播间");
        }

        String slug = req.getSlug() == null ? null : req.getSlug().trim().toLowerCase(Locale.ROOT);
        if (slug == null || slug.isEmpty()) {
            slug = generateSlug();
        }
        if (!slug.matches("^[a-z0-9][a-z0-9-]{2,62}$")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "slug 格式不对");
        }
        if (roomMapper.selectCount(new LambdaQueryWrapper<Room>().eq(Room::getSlug, slug)) > 0) {
            throw new ApiException(HttpStatus.CONFLICT, "slug 已被占用");
        }

        Room r = new Room();
        r.setSlug(slug);
        r.setTitle(req.getTitle().trim());
        r.setDescription(req.getDescription() == null ? null : req.getDescription().trim());
        r.setOwnerId(owner.getId());
        r.setStreamKey(newStreamKey());
        r.setStatus("OFFLINE");
        LocalDateTime now = LocalDateTime.now();
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        roomMapper.insert(r);
        return toResponse(r, owner, true, true);
    }

    /** 修改 title / description（只有房主） */
    @Transactional
    public RoomResponse update(String slug, UpdateRoomRequest req, SysUser user) {
        Room r = requireRoom(slug);
        requireOwner(r, user);

        if (req.getTitle() != null) {
            String t = req.getTitle().trim();
            if (t.isEmpty()) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "标题不能为空");
            }
            r.setTitle(t);
        }
        if (req.getDescription() != null) {
            r.setDescription(req.getDescription().trim());
        }
        r.setUpdatedAt(LocalDateTime.now());
        roomMapper.updateById(r);
        return toResponse(r, user, true, true);
    }

    /** 删除房间（只有房主）——messages 靠外键 ON DELETE CASCADE 一起删 */
    @Transactional
    public void delete(String slug, SysUser user) {
        Room r = requireRoom(slug);
        requireOwner(r, user);
        roomMapper.deleteById(r.getId());
    }

    /** 轮换 stream_key（只有房主）——旧 key 立即失效，OBS 得换新串流密钥 */
    @Transactional
    public RoomResponse rotateStreamKey(String slug, SysUser user) {
        Room r = requireRoom(slug);
        requireOwner(r, user);
        r.setStreamKey(newStreamKey());
        r.setUpdatedAt(LocalDateTime.now());
        roomMapper.updateById(r);
        return toResponse(r, user, true, true);
    }

    private Room requireRoom(String slug) {
        Room r = roomMapper.selectOne(new LambdaQueryWrapper<Room>().eq(Room::getSlug, slug));
        if (r == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "房间不存在");
        }
        return r;
    }

    private void requireOwner(Room r, SysUser user) {
        if (user == null || !r.getOwnerId().equals(user.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "只有房主可以操作");
        }
    }

    /** 房间不存在 / 非房主，都交给上面的两个方法抛 ApiException */

    private String newStreamKey() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 自动生成 room-xxxxxxxx（不依赖中文标题转拼音，够用就行） */
    private String generateSlug() {
        for (int i = 0; i < 5; i++) {
            String slug = "room-" + UUID.randomUUID().toString().substring(0, 8);
            if (roomMapper.selectCount(new LambdaQueryWrapper<Room>().eq(Room::getSlug, slug)) == 0) {
                return slug;
            }
        }
        throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "生成房间地址失败，请手动指定 slug");
    }

    private RoomResponse toResponse(Room r, SysUser owner, boolean mine, boolean includeKey) {
        return new RoomResponse(
                r.getSlug(),
                r.getTitle(),
                r.getDescription(),
                owner != null ? owner.getUsername() : null,
                r.getStatus(),
                mine,
                mine && includeKey ? r.getStreamKey() : null,
                r.getCreatedAt(),
                r.getUpdatedAt()
        );
    }
}
