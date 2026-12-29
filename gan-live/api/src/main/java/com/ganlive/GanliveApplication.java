package com.ganlive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * ganlive 后端入口。
 *
 * 端口 8082，路径约定：
 * - 对外 API: /api/**
 * - WebSocket（M5）: /ws
 * - 内网 RTMP 回调: /internal/rtmp/**
 */
@SpringBootApplication
public class GanliveApplication {

    public static void main(String[] args) {
        SpringApplication.run(GanliveApplication.class, args);
    }
}
