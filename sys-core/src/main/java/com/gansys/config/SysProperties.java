package com.gansys.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * sys 统一用户系统配置。
 *
 * <pre>
 * sys:
 *   server-url: http://sys-server:8084   # 独立 sys-server 地址（仅目录查询使用）
 *   internal-key: ...                    # 内部目录接口鉴权 key（与 sys-server 一致）
 *   jwt:
 *     secret: ...                # HS256 签名密钥（>= 32 字符；建议从环境变量注入）
 *     ttl-seconds: 604800        # token 有效期
 *     cookie-name: gansys_token  # HttpOnly cookie 名（Path=/，两边共享）
 *     cookie-secure: true       # 生产 HTTPS 应为 true
 *     issuer: gansys
 * </pre>
 */
@ConfigurationProperties(prefix = "sys")
@Data
public class SysProperties {

    private String serverUrl = "http://sys-server:8084";

    private String internalKey = "";

    private Jwt jwt = new Jwt();

    @Data
    public static class Jwt {

        private String secret = "";

        private long ttlSeconds = 604800;

        private String cookieName = "gansys_token";

        private boolean cookieSecure = true;

        private String issuer = "gansys";
    }
}
