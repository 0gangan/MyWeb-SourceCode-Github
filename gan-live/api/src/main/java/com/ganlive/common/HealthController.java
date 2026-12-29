package com.ganlive.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 健康检查接口：部署脚本 / nginx / 运维用它判断 ganlive-api 是否活着。
 *
 * 外部访问: https://0gangan.cn/ganlive/api/health
 * （主 nginx 把 /ganlive/api/ 去掉前缀转到本服务的 /api/health）
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public Map<String, Object> health() {
        // 用 LinkedHashMap 保证 JSON 字段顺序稳定，方便人看
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");
        body.put("app", "ganlive-api");
        body.put("time", Instant.now().toString());
        return body;
    }
}
