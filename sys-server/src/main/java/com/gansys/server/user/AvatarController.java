package com.gansys.server.user;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Optional;

/** 头像图片公开读取：头像 URL 带版本号，可长期缓存。 */
@RestController
@RequestMapping("/api/sys/avatar")
public class AvatarController {

    private final SysUserRepository users;

    public AvatarController(SysUserRepository users) {
        this.users = users;
    }

    @GetMapping("/{id}")
    public ResponseEntity<byte[]> avatar(@PathVariable long id) {
        Optional<byte[]> found = users.findAvatar(id);
        if (found.isEmpty() || found.get().length == 0) {
            return ResponseEntity.notFound().build();
        }
        byte[] data = found.get();
        MediaType type = AvatarImages.detectMediaType(data);
        return ResponseEntity.ok()
                .contentType(type != null ? type : MediaType.APPLICATION_OCTET_STREAM)
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .header("X-Content-Type-Options", "nosniff")
                .body(data);
    }
}
