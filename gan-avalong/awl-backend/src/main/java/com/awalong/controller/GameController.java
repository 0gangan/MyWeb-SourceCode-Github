package com.awalong.controller;

import com.awalong.common.ApiResult;
import com.awalong.dto.GameStartRequest;
import com.awalong.dto.GameVO;
import com.awalong.entity.GameHistory;
import com.awalong.service.GameService;
import com.gansys.auth.SysAuthService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 对局相关 REST 接口（session 感知：当前用户由共享会话解析，不信任客户端 userId）。
 */
@RestController
@RequestMapping("/api/game")
public class GameController {

    private final GameService gameService;
    private final SysAuthService sysAuthService;

    public GameController(GameService gameService, SysAuthService sysAuthService) {
        this.gameService = gameService;
        this.sysAuthService = sysAuthService;
    }

    /** 房主开始对局（分发身份） */
    @PostMapping("/start")
    public ApiResult<GameVO> start(HttpServletRequest request, @RequestBody GameStartRequest req) {
        Long hostId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.start(req.getRoomId(), hostId));
    }

    /** 查询对局详情（含各阶段状态；viewer 由会话解析） */
    @GetMapping("/{gameId}")
    public ApiResult<GameVO> detail(HttpServletRequest request, @PathVariable Long gameId) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.getGame(gameId, userId));
    }

    /** 查询对局最终结果 */
    @GetMapping("/{gameId}/result")
    public ApiResult<GameVO> result(@PathVariable Long gameId) {
        return ApiResult.ok(gameService.getResult(gameId));
    }

    /** 查询某用户的对局历史（用户由会话解析） */
    @GetMapping("/history")
    public ApiResult<List<GameHistory>> history(HttpServletRequest request) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.getHistory(userId));
    }

    /** 查询本人夜间身份信息（定向，供前端刷新/重连时拉取） */
    @GetMapping("/{gameId}/night")
    public ApiResult<Map<String, Object>> night(HttpServletRequest request, @PathVariable Long gameId) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(gameService.getNightInfo(gameId, userId));
    }
}
