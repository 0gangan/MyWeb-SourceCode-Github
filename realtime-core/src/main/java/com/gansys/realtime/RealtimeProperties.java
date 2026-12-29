package com.gansys.realtime;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 共享实时层配置（所有业务默认即可用，无需在各自 application.yml 里写）。
 *
 * <pre>
 * gansys:
 *   realtime:
 *     endpoint: /ws                  # 容器内（nginx 转发后）的 STOMP 握手地址
 *     application-destination-prefix: /app
 *     user-destination-prefix: /user
 *     broker-destinations: [/topic, /queue]
 *     allowed-origin-patterns: ["*"]
 * </pre>
 */
@ConfigurationProperties(prefix = "gansys.realtime")
@Data
public class RealtimeProperties {

    private String endpoint = "/ws";

    private String applicationDestinationPrefix = "/app";

    private String userDestinationPrefix = "/user";

    private String[] brokerDestinations = {"/topic", "/queue"};

    private String[] allowedOriginPatterns = {"*"};
}
