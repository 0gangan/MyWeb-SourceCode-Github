package com.ganxiangqi.controller;

import com.ganxiangqi.common.ApiResult;
import com.ganxiangqi.dto.AiGameRequest;
import com.ganxiangqi.dto.AiInfoVO;
import com.ganxiangqi.dto.GameStartRequest;
import com.ganxiangqi.dto.GameVO;
import com.ganxiangqi.service.AiGameService;
import com.gansys.auth.SysAuthService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 中国象棋 AI 对局接口。用户身份仍完全由 sys JWT 会话解析。
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiGameService aiGameService;
    private final SysAuthService sysAuthService;

    /** AI 棋手能力与可选难度（不返回任何密钥或上游地址）。 */
    @GetMapping("/info")
    public ApiResult<AiInfoVO> info() {
        return ApiResult.ok(aiGameService.info());
    }

    /** 创建人机房间并立即开局；创建者执红，AI 执黑。 */
    @PostMapping("/games")
    public ApiResult<GameVO> create(HttpServletRequest request,
                                    @RequestBody(required = false) AiGameRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(aiGameService.createAndStart(userId, req == null ? null : req.getLevel()));
    }

    /** 用已有 AI 房间恢复对局（只允许房主）。 */
    @PostMapping("/start")
    public ApiResult<GameVO> start(HttpServletRequest request,
                                   @RequestBody(required = false) GameStartRequest req) {
        Long userId = sysAuthService.currentUser(request).getId();
        return ApiResult.ok(aiGameService.resume(req == null ? null : req.roomId(), userId));
    }
}
