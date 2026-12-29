package com.ganlive.message;

import com.ganlive.message.dto.MessageResponse;
import com.ganlive.message.dto.SendMessageRequest;
import com.ganlive.common.ApiException;
import com.gansys.user.SysUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 评论 REST 接口（全部需要登录）。
 *
 * <pre>
 * GET  /api/rooms/{slug}/messages?before=<messageId>&limit=50   最近三天历史（时间正序返回）
 * POST /api/rooms/{slug}/messages {content}            发言（保存后推送到 /topic/rooms/{slug}）
 * </pre>
 */
@RestController
@RequestMapping("/api/rooms/{slug}/messages")
public class MessageController {

    private final MessageService messageService;

    public MessageController(MessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping
    public List<MessageResponse> history(@PathVariable String slug,
                                         @RequestParam(required = false) String before,
                                         @RequestParam(defaultValue = "50") int limit) {
        return messageService.history(slug, before, limit);
    }

    @PostMapping
    public ResponseEntity<MessageResponse> send(@PathVariable String slug,
                                                @Valid @RequestBody SendMessageRequest req,
                                                Authentication auth) {
        if (auth == null || !(auth.getPrincipal() instanceof SysUser user)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "未登录");
        }
        MessageResponse resp = messageService.send(slug, req.getContent(), user.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }
}
