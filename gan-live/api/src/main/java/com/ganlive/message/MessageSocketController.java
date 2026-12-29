package com.ganlive.message;

import com.ganlive.common.ApiException;
import com.ganlive.message.dto.SendMessageRequest;
import com.gansys.realtime.SysPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/**
 * 通过 STOMP 发言：客户端 SEND 到 /app/rooms/{slug}/messages，body 为 {"content":"..."}。
 * 保存后广播到 /topic/rooms/{slug}（和 REST 发言走同一条路）。
 *
 * <p>Principal 由共享 realtime-core 的握手处理器统一为 {@link SysPrincipal}；
 * 这里用 userId 调 MessageService（与 REST 发言走同一条路）。</p>
 */
@Controller
public class MessageSocketController {

    private final MessageService messageService;

    public MessageSocketController(MessageService messageService) {
        this.messageService = messageService;
    }

    @MessageMapping("/rooms/{slug}/messages")
    public void send(@DestinationVariable String slug,
                     @Payload SendMessageRequest req,
                     Principal principal) {
        if (!(principal instanceof SysPrincipal user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        messageService.send(slug, req.getContent(), user.getUserId());
    }
}
