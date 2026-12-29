package com.ganxiangqi.controller;

import com.ganxiangqi.common.ApiResult;
import com.ganxiangqi.dto.GameStartRequest;
import com.ganxiangqi.dto.GameVO;
import com.ganxiangqi.dto.MoveRequest;
import com.ganxiangqi.dto.UndoRespondRequest;
import com.ganxiangqi.service.GameService;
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
 * 中国象棋对局接口：开局、查询、落子、认输、悔棋协商。
 */
@RestController
@RequestMapping("/api/game")
@RequiredArgsConstructor
public class GameController {

    private final GameService gameService;
    private final SysAuthService sysAuthService;

    /** 房主开始对局 */
    @PostMapping("/start")
    public ApiResult<GameVO> start(HttpServletRequest request, @RequestBody(required = false) GameStartRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.start(req == null ? null : req.roomId(), userId));
    }

    /** 查询对局详情（含棋盘、合法走法、棋谱） */
    @GetMapping("/{gameId}")
    public ApiResult<GameVO> detail(@PathVariable Long gameId) {
        return ApiResult.ok(gameService.getGame(gameId));
    }

    /** 落子：由后端校验行棋方与全部象棋规则 */
    @PostMapping("/{gameId}/move")
    public ApiResult<GameVO> move(HttpServletRequest request, @PathVariable Long gameId,
                                  @RequestBody(required = false) MoveRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.move(gameId, userId, req));
    }

    /** 认输 */
    @PostMapping("/{gameId}/resign")
    public ApiResult<GameVO> resign(HttpServletRequest request, @PathVariable Long gameId) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.resign(gameId, userId));
    }

    /** 申请悔棋：撤回自己最近一步，等待对手回应 */
    @PostMapping("/{gameId}/undo/request")
    public ApiResult<GameVO> requestUndo(HttpServletRequest request, @PathVariable Long gameId) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.requestUndo(gameId, userId));
    }

    /** 对手同意或拒绝悔棋申请 */
    @PostMapping("/{gameId}/undo/respond")
    public ApiResult<GameVO> respondUndo(HttpServletRequest request, @PathVariable Long gameId,
                                         @RequestBody(required = false) UndoRespondRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.respondUndo(gameId, userId, req == null ? null : req.accept()));
    }

    /** 申请人撤销尚未回应的悔棋申请 */
    @PostMapping("/{gameId}/undo/cancel")
    public ApiResult<GameVO> cancelUndo(HttpServletRequest request, @PathVariable Long gameId) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.cancelUndo(gameId, userId));
    }
}
