package com.awalong.ws.message;

import lombok.Data;

/**
 * WebRTC 信令请求（offer / answer / ICE candidate 中转）。
 *
 * <p>后端仅做点对点转发：fromUserId 发起的信令定向发送给 toUserId。</p>
 */
@Data
public class WebRtcSignalRequest {

    private Long fromUserId;

    private Long toUserId;

    /** SDP offer/answer */
    private Object description;

    /** ICE candidate */
    private Object candidate;
}
