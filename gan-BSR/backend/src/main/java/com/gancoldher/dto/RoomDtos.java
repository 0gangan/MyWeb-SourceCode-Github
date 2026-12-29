package com.gancoldher.dto;

import lombok.Data;

import java.util.Map;

/**
 * 房间接口的请求体。用户身份永远来自登录态，不接收客户端传入的 userId。
 */
public final class RoomDtos {

    private RoomDtos() {
    }

    @Data
    public static class CreateRoomRequest {
        private Integer seats;
    }

    @Data
    public static class JoinRoomRequest {
        private String code;
    }

    @Data
    public static class AddBotRequest {
        private String code;
    }

    @Data
    public static class RemoveBotRequest {
        private String code;
        private Long botId;
    }

    @Data
    public static class ActionRequest {
        private String cardId;
        private String action;
        private Long targetId;
    }

    @Data
    public static class PromptRequest {
        private String promptId;
        private Map<String, Object> answer;
    }
}
