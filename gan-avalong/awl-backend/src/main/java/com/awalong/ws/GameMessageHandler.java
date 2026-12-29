package com.awalong.ws;

import com.awalong.service.GameService;
import com.awalong.ws.message.AssassinateRequest;
import com.awalong.ws.message.GameMessage;
import com.awalong.ws.message.MessageType;
import com.awalong.ws.message.ProposeRequest;
import com.awalong.ws.message.QuestVoteRequest;
import com.awalong.ws.message.VoteRequest;
import com.awalong.ws.message.WebRtcSignalRequest;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

/**
 * 游戏进行中的 WebSocket 指令入口（STOMP）。
 *
 * <p>客户端发送目标：/app/game/{gameId}/propose|vote|quest|assassinate。</p>
 */
@Controller
public class GameMessageHandler {

    private final GameService gameService;
    private final WsMessageService wsMessageService;

    public GameMessageHandler(GameService gameService, WsMessageService wsMessageService) {
        this.gameService = gameService;
        this.wsMessageService = wsMessageService;
    }

    @MessageMapping("/game/{gameId}/propose")
    public void propose(@DestinationVariable Long gameId, ProposeRequest request) {
        gameService.propose(gameId, request);
    }

    @MessageMapping("/game/{gameId}/vote")
    public void vote(@DestinationVariable Long gameId, VoteRequest request) {
        gameService.voteTeam(gameId, request);
    }

    @MessageMapping("/game/{gameId}/quest")
    public void quest(@DestinationVariable Long gameId, QuestVoteRequest request) {
        gameService.questVote(gameId, request);
    }

    @MessageMapping("/game/{gameId}/assassinate")
    public void assassinate(@DestinationVariable Long gameId, AssassinateRequest request) {
        gameService.assassinate(gameId, request);
    }

    // ==================== WebRTC 语音信令中转 ====================

    @MessageMapping("/webrtc/offer")
    public void webrtcOffer(WebRtcSignalRequest request) {
        relay(request, MessageType.WEBRTC_OFFER);
    }

    @MessageMapping("/webrtc/answer")
    public void webrtcAnswer(WebRtcSignalRequest request) {
        relay(request, MessageType.WEBRTC_ANSWER);
    }

    @MessageMapping("/webrtc/ice")
    public void webrtcIce(WebRtcSignalRequest request) {
        relay(request, MessageType.WEBRTC_ICE);
    }

    private void relay(WebRtcSignalRequest request, String type) {
        if (request.getToUserId() == null) {
            return;
        }
        wsMessageService.sendToUser(request.getToUserId(),
                new GameMessage(type, null, null, request));
    }
}
