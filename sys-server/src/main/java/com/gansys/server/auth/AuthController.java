package com.gansys.server.auth;

import com.gansys.auth.SysUserView;
import com.gansys.server.user.AvatarImages;
import com.gansys.server.user.UserRow;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

/**
 * 全站统一账号接口：https://0gangan.cn/api/sys/auth/*
 * 业务后端不再提供自己的登录/注册接口。
 */
@RestController
@RequestMapping("/api/sys/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public SysUserView login(@Valid @RequestBody LoginRequest req, HttpServletResponse response) {
        UserRow user = authService.authenticate(req.getUsername(), req.getPassword());
        authService.writeCookie(response, user);
        return user.toView();
    }

    @PostMapping("/register")
    public ResponseEntity<SysUserView> register(@Valid @RequestBody RegisterRequest req) {
        UserRow user = authService.register(req);
        return ResponseEntity.status(HttpStatus.CREATED).body(user.toView());
    }

    @GetMapping("/me")
    public SysUserView me(HttpServletRequest request) {
        return authService.requireUser(request).toView();
    }

    /** 改名成功后重签当前浏览器的 cookie；其他设备上的旧 token 在到期前仍可验签（claim 中姓名可能滞后）。 */
    @PatchMapping("/me")
    public SysUserView updateUsername(@Valid @RequestBody UpdateUsernameRequest req,
                                      HttpServletRequest request,
                                      HttpServletResponse response) {
        UserRow current = authService.requireUser(request);
        UserRow updated = authService.changeUsername(current, req.getUsername());
        authService.writeCookie(response, updated);
        return updated.toView();
    }

    /** 改密后 pwv 变化，sys-server 账号接口会拒绝旧 token；给当前浏览器重发新 cookie 保持登录。业务后端只验签，旧 token 到 exp 前仍可用。 */
    @PostMapping("/password")
    public Map<String, Object> changePassword(@Valid @RequestBody ChangePasswordRequest req,
                                               HttpServletRequest request,
                                               HttpServletResponse response) {
        UserRow current = authService.requireUser(request);
        UserRow updated = authService.changePassword(current, req.getCurrentPassword(), req.getNewPassword());
        authService.writeCookie(response, updated);
        return Map.of("ok", true);
    }

    /** 更换头像：接收图片文件，校验后直接以二进制存入 gansys.users.avatar，不经过 OSS。 */
    @PostMapping(value = "/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public SysUserView updateAvatar(@RequestParam("file") MultipartFile file, HttpServletRequest request) {
        UserRow current = authService.requireUser(request);
        byte[] avatar = AvatarImages.read(file);
        return authService.changeAvatar(current, avatar).toView();
    }

    /** 恢复默认头像（蓝底首字母）：清空数据库中的头像二进制。 */
    @DeleteMapping("/avatar")
    public SysUserView resetAvatar(HttpServletRequest request) {
        UserRow current = authService.requireUser(request);
        return authService.resetAvatar(current).toView();
    }

    @PostMapping("/logout")
    public Map<String, Object> logout(HttpServletResponse response) {
        authService.clearCookie(response);
        return Map.of("ok", true);
    }
}
