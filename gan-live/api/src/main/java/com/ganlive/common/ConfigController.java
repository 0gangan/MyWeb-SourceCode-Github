package com.ganlive.common;

import com.ganlive.media.RtmpCallbackService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 前端用到的运行时配置（M6）：OBS 的 RTMP 服务器地址、最大并发直播数等。
 * 需要登录才能读（/api/** 都被 SecurityConfig 要求 authenticated）。
 */
@RestController
@RequestMapping("/api")
public class ConfigController {

    private final String rtmpApp;
    private final String publicHost;

    public ConfigController(@Value("${ganlive.rtmp-app:}") String rtmpApp,
                            @Value("${ganlive.public-host:}") String publicHost) {
        this.rtmpApp = rtmpApp;
        this.publicHost = publicHost;
    }

    @GetMapping("/config")
    public Map<String, Object> config() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("rtmpApp", rtmpApp);
        // OBS 服务器地址：rtmp://<公网主机>/<RTMP_APP>
        m.put("rtmpServer", "rtmp://" + publicHost + "/" + rtmpApp);
        m.put("publicHost", publicHost);
        m.put("maxLiveRooms", RtmpCallbackService.MAX_LIVE_ROOMS);
        // 播放（WHEP）走主 nginx 的 /stream/<slug>/whep
        m.put("whepBase", "/stream");
        return m;
    }
}
