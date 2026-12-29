package com.ganlive.media;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * nginx-rtmp 回调入口（只在 Docker 内网可达，主 nginx 不对外暴露 /internal/）。
 *
 * <p>nginx-rtmp 把 on_publish / on_publish_done 的字段以表单参数 POST 过来，
 * 我们只关心 name（= {@code <slug>__<stream_key>}）。返回 2xx 表示允许。</p>
 */
@RestController
@RequestMapping("/internal/rtmp")
public class RtmpCallbackController {

    private final RtmpCallbackService rtmpCallbackService;

    public RtmpCallbackController(RtmpCallbackService rtmpCallbackService) {
        this.rtmpCallbackService = rtmpCallbackService;
    }

    @PostMapping("/on_publish")
    public ResponseEntity<Void> onPublish(@RequestParam("name") String name) {
        rtmpCallbackService.onPublish(name);
        return ResponseEntity.ok().build();
    }

    @PostMapping("/on_publish_done")
    public ResponseEntity<Void> onPublishDone(@RequestParam("name") String name) {
        rtmpCallbackService.onPublishDone(name);
        return ResponseEntity.ok().build();
    }
}
