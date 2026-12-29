package com.gansys.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gansys.config.SysProperties;
import com.gansys.user.SysUser;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * sys 的 JWT（HS256）签发/校验。纯 JDK 实现，不引第三方 JWT 库。
 *
 * <p>claims: sub=userId, username, role, iat, exp, pwv（passwordHash 摘要前缀）。
 * sys-server 与三个业务后端使用同一个 secret 和同一个 cookie，因此登录一次全站通用。
 * 业务后端只做无状态本地验签，不校验 pwv；pwv 仅由 sys-server 的账号接口核对，
 * 所以改密或改名后，旧 JWT 在业务后端仍可用到 exp（ttl-seconds），详见项目内部认证文档。</p>
 */
public class SysJwtService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Base64.Encoder B64_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DEC = Base64.getUrlDecoder();
    private static final String ALG = "HS256";

    private final byte[] secret;
    private final long ttlSeconds;
    private final String issuer;

    public SysJwtService(SysProperties properties) {
        SysProperties.Jwt jwt = properties.getJwt();
        String rawSecret = jwt.getSecret();
        if (rawSecret == null || rawSecret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("sys.jwt.secret 未配置或太短（至少 32 字节）；请设置环境变量 SYS_JWT_SECRET");
        }
        this.secret = rawSecret.getBytes(StandardCharsets.UTF_8);
        this.ttlSeconds = jwt.getTtlSeconds();
        this.issuer = jwt.getIssuer();
    }

    public long getTtlSeconds() {
        return ttlSeconds;
    }

    public String issue(SysUser user) {
        long now = Instant.now().getEpochSecond();
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", ALG);
        header.put("typ", "JWT");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sub", String.valueOf(user.getId()));
        payload.put("username", user.getUsername());
        payload.put("role", user.getRole());
        payload.put("iss", issuer);
        payload.put("iat", now);
        payload.put("exp", now + ttlSeconds);
        payload.put("pwv", passwordVersion(user.getPasswordHash()));
        try {
            String h = B64_ENC.encodeToString(MAPPER.writeValueAsBytes(header));
            String p = B64_ENC.encodeToString(MAPPER.writeValueAsBytes(payload));
            String signingInput = h + "." + p;
            String sig = B64_ENC.encodeToString(sign(signingInput));
            return signingInput + "." + sig;
        } catch (Exception e) {
            throw new IllegalStateException("签发 JWT 失败", e);
        }
    }

    /** 解析并校验 token；无效/过期返回 empty */
    public Optional<Claims> parse(String token) {
        if (token == null) {
            return Optional.empty();
        }
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return Optional.empty();
            }
            byte[] expected = sign(parts[0] + "." + parts[1]);
            byte[] actual = B64_DEC.decode(parts[2]);
            if (!MessageDigest.isEqual(expected, actual)) {
                return Optional.empty();
            }
            JsonNode header = MAPPER.readTree(B64_DEC.decode(parts[0]));
            if (!ALG.equals(header.path("alg").asText())) {
                return Optional.empty();
            }
            JsonNode payload = MAPPER.readTree(B64_DEC.decode(parts[1]));
            long exp = payload.path("exp").asLong(0);
            if (exp <= Instant.now().getEpochSecond()) {
                return Optional.empty();
            }
            long uid = Long.parseLong(payload.path("sub").asText());
            return Optional.of(new Claims(
                    uid,
                    payload.path("username").asText(null),
                    payload.path("role").asText(null),
                    payload.path("iat").asLong(0),
                    exp,
                    payload.path("pwv").asText("")));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** token 里的 pwv 是否仍对应用户当前密码（改密码后旧 token 失效） */
    public boolean matchesPasswordVersion(SysUser user, Claims claims) {
        if (user == null || claims == null) {
            return false;
        }
        return passwordVersion(user.getPasswordHash()).equals(claims.getPasswordVersion());
    }

    public static String passwordVersion(String passwordHash) {
        if (passwordHash == null) {
            return "";
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(passwordHash.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < 8; i++) {
                sb.append(String.format("%02x", digest[i]));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private byte[] sign(String input) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret, "HmacSHA256"));
        return mac.doFinal(input.getBytes(StandardCharsets.UTF_8));
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Claims {
        private Long userId;
        private String username;
        private String role;
        private long issuedAt;
        private long expiresAt;
        private String passwordVersion;
    }
}
