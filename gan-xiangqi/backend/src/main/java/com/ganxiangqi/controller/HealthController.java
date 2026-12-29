package com.ganxiangqi.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public Map<String, Object> health() {
        return Map.of("code", 0, "data", Map.of(
                "status", "UP",
                "app", "xiangqi-backend",
                "time", LocalDateTime.now().toString()
        ));
    }
}
