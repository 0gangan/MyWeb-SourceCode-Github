package com.gansys.server.user;

import com.gansys.auth.SysUserView;
import com.gansys.config.SysProperties;
import com.gansys.server.web.ApiException;
import com.gansys.user.HttpSysDirectoryClient;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * 仅内网使用的用户目录：业务后端凭 X-Sys-Internal-Key 查展示名/头像，公网不通过 Nginx 暴露该前缀。
 */
@RestController
@RequestMapping("/api/sys/directory")
public class DirectoryController {

    private final SysUserRepository users;
    private final byte[] expectedKey;

    public DirectoryController(SysUserRepository users, SysProperties properties) {
        this.users = users;
        String key = properties.getInternalKey();
        if (key == null || key.isBlank()) {
            throw new IllegalStateException("sys.internal-key 未配置，拒绝启动 sys-server");
        }
        this.expectedKey = key.getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/users/{id}")
    public SysUserView byId(@PathVariable("id") long id, HttpServletRequest request) {
        requireInternalKey(request);
        return users.findById(id).map(UserRow::toView)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
    }

    @GetMapping("/users/by-username")
    public SysUserView byUsername(@RequestParam("username") String username, HttpServletRequest request) {
        requireInternalKey(request);
        if (username.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "username 不能为空");
        }
        return users.findByUsername(username).map(UserRow::toView)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "用户不存在"));
    }

    @GetMapping("/users")
    public List<SysUserView> byIds(@RequestParam("ids") String ids, HttpServletRequest request) {
        requireInternalKey(request);
        List<Long> parsed = new ArrayList<>();
        for (String part : ids.split(",")) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                parsed.add(Long.parseLong(trimmed));
            } catch (NumberFormatException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "ids 格式不正确");
            }
        }
        if (parsed.size() > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "单次最多查询 500 个用户");
        }
        return users.findByIds(parsed).stream().map(UserRow::toView).toList();
    }

    private void requireInternalKey(HttpServletRequest request) {
        String actual = request.getHeader(HttpSysDirectoryClient.INTERNAL_KEY_HEADER);
        if (actual == null || !MessageDigest.isEqual(expectedKey, actual.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "无权访问用户目录");
        }
    }
}
