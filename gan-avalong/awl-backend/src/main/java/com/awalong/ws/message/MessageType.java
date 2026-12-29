package com.awalong.ws.message;

/**
 * WebSocket 消息类型常量，前端据 type 字段分发。
 */
public final class MessageType {

    private MessageType() {
    }

    /** 房间广播：加入/离开/开始/阶段切换 */
    public static final String ROOM_UPDATE = "ROOM_UPDATE";

    /** 夜间身份告知（定向私聊） */
    public static final String NIGHT_INFO = "NIGHT_INFO";

    /** 阶段切换广播 */
    public static final String PHASE_CHANGE = "PHASE_CHANGE";

    /** 队长提交队员名单（入站 + 广播） */
    public static final String PROPOSE_TEAM = "PROPOSE_TEAM";

    /** 名单投票结果广播 */
    public static final String TEAM_VOTE_RESULT = "TEAM_VOTE_RESULT";

    /** 任务结果公布广播 */
    public static final String QUEST_RESULT = "QUEST_RESULT";

    /** 进入刺杀阶段广播 */
    public static final String ASSASSIN_PHASE = "ASSASSIN_PHASE";

    /** 刺杀目标（入站） */
    public static final String ASSASSIN_TARGET = "ASSASSIN_TARGET";

    /** 游戏结束广播 */
    public static final String GAME_OVER = "GAME_OVER";

    /** 湖中仙女查看结果（定向，预留） */
    public static final String LADY_OF_LAKE = "LADY_OF_LAKE";

    /** WebRTC 语音信令：SDP offer */
    public static final String WEBRTC_OFFER = "WEBRTC_OFFER";

    /** WebRTC 语音信令：SDP answer */
    public static final String WEBRTC_ANSWER = "WEBRTC_ANSWER";

    /** WebRTC 语音信令：ICE candidate */
    public static final String WEBRTC_ICE = "WEBRTC_ICE";
}
