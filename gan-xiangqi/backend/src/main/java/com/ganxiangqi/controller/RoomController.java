package com.ganxiangqi.controller;

import com.ganxiangqi.common.ApiResult;
import com.ganxiangqi.common.BusinessException;
import com.ganxiangqi.dto.RoomJoinRequest;
import com.ganxiangqi.dto.RoomVO;
import com.ganxiangqi.service.RoomService;
import com.gansys.auth.SysAuthService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 中国象棋房间接口。当前用户由 sys 的 JWT 会话解析，不信任客户端 userId。
 */
@RestController
@RequestMapping("/api/room")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;
    private final SysAuthService sysAuthService;

    /** 创建房间（创建者自动成为红方 / 房主） */
    @PostMapping("/create")
    public ApiResult<RoomVO> create(HttpServletRequest request) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(roomService.create(userId));
    }

    /** 输入 6 位房间码加入（第二位玩家执黑） */
    @PostMapping("/join")
    public ApiResult<RoomVO> join(HttpServletRequest request, @RequestBody(required = false) RoomJoinRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        if (req == null) {
            throw new BusinessException("房间码不能为空");
        }
        return ApiResult.ok(roomService.join(userId, req.roomCode()));
    }

    /** 查询房间状态 */
    @GetMapping("/{roomCode}")
    public ApiResult<RoomVO> get(@PathVariable String roomCode) {
        return ApiResult.ok(roomService.getByRoomCode(roomCode));
    }

    /** 离开等待中的房间 */
    @PostMapping("/leave")
    public ApiResult<RoomVO> leave(HttpServletRequest request, @RequestBody(required = false) RoomJoinRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        if (req == null) {
            throw new BusinessException("房间码不能为空");
        }
        return ApiResult.ok(roomService.leave(userId, req.roomCode()));
    }
}
