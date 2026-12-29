package com.ganxiangqi.service;

import com.ganxiangqi.ai.AiLevel;
import com.ganxiangqi.ai.AiProperties;
import com.ganxiangqi.common.BusinessException;
import com.ganxiangqi.dto.AiInfoVO;
import com.ganxiangqi.dto.AiLevelVO;
import com.ganxiangqi.dto.GameVO;
import com.ganxiangqi.dto.RoomVO;
import com.ganxiangqi.model.RoomRecord;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * 人机对局入口：复用真实用户的 sys 会话、6 位房间码机制，以及同一套开局/走子/棋谱。
 */
@Service
@RequiredArgsConstructor
public class AiGameService {

    private final RoomService roomService;
    private final GameService gameService;
    private final AiProperties props;

    /** 创建 AI 房间并由真实用户（红方）立即开局，黑方由后台 AI 棋手执子。 */
    public GameVO createAndStart(Long hostId, String levelCode) {
        RoomVO room = roomService.createAi(hostId, levelCode);
        return gameService.start(room.roomId(), hostId);
    }

    /** 刷新/切设备后可用房间码找回人机房间，再由原房主恢复同一盘对局。 */
    public GameVO resume(Long roomId, Long userId) {
        RoomRecord room = roomService.requireRoom(roomId);
        if (!AiLevel.isAiId(room.blackUserId())) {
            throw new BusinessException("这不是人机对局房间");
        }
        return gameService.start(roomId, userId);
    }

    public AiInfoVO info() {
        List<AiLevelVO> levels = Arrays.stream(AiLevel.values())
                .map(level -> new AiLevelVO(level.getCode(), level.getLabel(), level.getNickname(),
                        level.getUserId(), level.getDescription()))
                .toList();
        boolean available = props.hasLlmKey();
        String message;
        if (available) {
            message = "LangChain4j 已接入 " + props.getModel() + "；模型超时或返回异常时自动切换本地棋力引擎。";
        } else if (props.isLlmEnabled()) {
            message = "AI 棋手已就绪（本地棋力引擎）。配置 XIANGQI_AI_API_KEY 后可启用 LangChain4j 大模型选子。";
        } else {
            message = "AI 棋手已就绪（本地棋力引擎）。LangChain4j 已接入，开启后配置密钥即可启用大模型选子。";
        }
        String mode = available ? "langchain4j+local-fallback" : "local-fallback";
        return new AiInfoVO(available, props.isLlmEnabled(), mode, "LangChain4j", props.getModel(), message, levels);
    }
}
