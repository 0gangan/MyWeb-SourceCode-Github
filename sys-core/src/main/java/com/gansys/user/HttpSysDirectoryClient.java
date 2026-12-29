package com.gansys.user;

import com.gansys.auth.SysUserView;
import com.gansys.config.SysProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * sys-server 内部用户目录的 HTTP 客户端。
 *
 * <p>只用于展示名/头像/历史用户名等辅助信息；JWT 验签不依赖网络。
 * 目录临时不可用时返回空，由演示层降级（不把用户打成未登录）。</p>
 */
public class HttpSysDirectoryClient implements SysDirectory {

    public static final String INTERNAL_KEY_HEADER = "X-Sys-Internal-Key";

    private static final Logger log = LoggerFactory.getLogger(HttpSysDirectoryClient.class);

    private final RestClient client;
    private final String internalKey;

    public HttpSysDirectoryClient(SysProperties properties) {
        this(properties.getServerUrl(), properties.getInternalKey());
    }

    public HttpSysDirectoryClient(String serverUrl, String internalKey) {
        String base = serverUrl == null ? "" : serverUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        if (base.isEmpty()) {
            throw new IllegalArgumentException("sys.server-url 未配置");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(3000);
        this.client = RestClient.builder().baseUrl(base).requestFactory(factory).build();
        this.internalKey = internalKey == null ? "" : internalKey;
    }

    @Override
    public Optional<SysUser> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return getOne("/api/sys/directory/users/{id}", id);
    }

    @Override
    public Optional<SysUser> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        return getOne("/api/sys/directory/users/by-username?username={username}", username);
    }

    @Override
    public List<SysUser> findByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        String joined = ids.stream()
                .filter(Objects::nonNull)
                .distinct()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
        if (joined.isEmpty()) {
            return List.of();
        }
        try {
            SysUserView[] found = client.get()
                    .uri(builder -> builder.path("/api/sys/directory/users")
                            .queryParam("ids", joined).build())
                    .header(INTERNAL_KEY_HEADER, internalKey)
                    .retrieve()
                    .body(SysUserView[].class);
            if (found == null) {
                return List.of();
            }
            return Arrays.stream(found).filter(Objects::nonNull).map(this::toUser).toList();
        } catch (RestClientException e) {
            log.warn("查询 sys 用户目录失败: {}", e.getMessage());
            return List.of();
        }
    }

    private Optional<SysUser> getOne(String uriTemplate, Object... uriVariables) {
        try {
            SysUserView found = client.get()
                    .uri(uriTemplate, uriVariables)
                    .header(INTERNAL_KEY_HEADER, internalKey)
                    .retrieve()
                    .body(SysUserView.class);
            return Optional.ofNullable(found).map(this::toUser);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() != 404) {
                log.warn("查询 sys 用户目录失败（HTTP {}）", e.getStatusCode().value());
            }
            return Optional.empty();
        } catch (RestClientException e) {
            log.warn("查询 sys 用户目录失败: {}", e.getMessage());
            return Optional.empty();
        }
    }

    private SysUser toUser(SysUserView view) {
        SysUser user = new SysUser();
        user.setId(view.getId());
        user.setUsername(view.getUsername());
        user.setAvatar(view.getAvatar());
        user.setRole(view.getRole());
        user.setCreatedAt(view.getCreatedAt());
        return user;
    }
}
