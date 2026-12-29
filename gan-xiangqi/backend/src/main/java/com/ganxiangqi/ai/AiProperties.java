package com.ganxiangqi.ai;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * AI 配置。密钥只从环境变量/部署环境文件注入，不写入仓库或接口响应。
 */
@Component
@ConfigurationProperties(prefix = "xiangqi.ai")
@Getter
@Setter
public class AiProperties {

    private boolean llmEnabled = true;
    private String apiKey = "";
    private String baseUrl = "https://api.deepseek.com/v1";
    private String model = "deepseek-chat";
    private int timeoutSeconds = 25;
    private int maxRetries = 0;
    private double temperature = 0.2;
    private long minThinkMillis = 350L;
    private long recoverIntervalMs = 3000L;

    public boolean hasLlmKey() {
        return llmEnabled && apiKey != null && !apiKey.isBlank();
    }
}
