package com.awalong.controller;

import com.awalong.common.ApiResult;
import com.awalong.dto.RoomCreateRequest;
import com.awalong.dto.RoomJoinRequest;
import com.awalong.dto.RoomVO;
import com.awalong.service.RoomService;
import com.gansys.auth.SysAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 房间相关 REST 接口（session 感知：当前用户由共享会话解析，不信任客户端 userId）。
 */
@RestController
@RequestMapping("/api/room")
public class RoomController {

    private final RoomService roomService;
    private final SysAuthService sysAuthService;

    public RoomController(RoomService roomService, SysAuthService sysAuthService) {
        this.roomService = roomService;
        this.sysAuthService = sysAuthService;
    }

    /** 创建房间，返回 roomCode + roomId（房主自动入座） */
    @PostMapping("/create")
    public ApiResult<RoomVO> create(HttpServletRequest request, @RequestBody RoomCreateRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(roomService.create(userId, req.getMaxPlayers()));
    }

    /** 通过 roomCode 加入 */
    @PostMapping("/join")
    public ApiResult<RoomVO> join(HttpServletRequest request, @RequestBody RoomJoinRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(roomService.join(userId, req.getRoomCode()));
    }

    /** 查询房间状态 */
    @GetMapping("/{roomCode}")
    public ApiResult<RoomVO> get(@PathVariable String roomCode) {
        return ApiResult.ok(roomService.getByRoomCode(roomCode));
    }

    /** 离开房间 */
    @PostMapping("/leave")
    public ApiResult<RoomVO> leave(HttpServletRequest request, @RequestBody RoomJoinRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(roomService.leave(userId, req.getRoomCode()));
    }
}
