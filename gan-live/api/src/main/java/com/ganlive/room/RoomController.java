package com.ganlive.room;

import com.ganlive.common.ApiException;
import com.ganlive.room.dto.CreateRoomRequest;
import com.ganlive.room.dto.RoomResponse;
import com.ganlive.room.dto.UpdateRoomRequest;
import com.gansys.user.SysUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 房间接口（全部需要登录，SecurityConfig 里 /api/** authenticated）。
 *
 * <pre>
 * GET    /api/rooms                         房间列表
 * POST   /api/rooms                         创建房间
 * GET    /api/rooms/{slug}                  房间详情（房主才带 stream_key）
 * PATCH  /api/rooms/{slug}                  修改 title / description（房主）
 * DELETE /api/rooms/{slug}                  删除房间（房主）
 * POST   /api/rooms/{slug}/stream-key/rotate  轮换推流 key（房主）
 * </pre>
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final RoomService roomService;

    public RoomController(RoomService roomService) {
        this.roomService = roomService;
    }

    @GetMapping
    public List<RoomResponse> list(Authentication auth) {
        return roomService.list(currentUser(auth));
    }

    @PostMapping
    public ResponseEntity<RoomResponse> create(@Valid @RequestBody CreateRoomRequest req, Authentication auth) {
        RoomResponse r = roomService.create(req, currentUser(auth));
        return ResponseEntity.status(HttpStatus.CREATED).body(r);
    }

    @GetMapping("/{slug}")
    public RoomResponse detail(@PathVariable String slug, Authentication auth) {
        return roomService.detail(slug, currentUser(auth));
    }

    @PatchMapping("/{slug}")
    public RoomResponse update(@PathVariable String slug,
                               @Valid @RequestBody UpdateRoomRequest req,
                               Authentication auth) {
        return roomService.update(slug, req, currentUser(auth));
    }

    @DeleteMapping("/{slug}")
    public ResponseEntity<Void> delete(@PathVariable String slug, Authentication auth) {
        roomService.delete(slug, currentUser(auth));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{slug}/stream-key/rotate")
    public RoomResponse rotateStreamKey(@PathVariable String slug, Authentication auth) {
        return roomService.rotateStreamKey(slug, currentUser(auth));
    }

    /** 从 Security 的 Authentication 拿 sys-core 验签后的当前用户 */
    private SysUser currentUser(Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof SysUser user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        return user;
    }
}
