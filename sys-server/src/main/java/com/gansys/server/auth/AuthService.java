package com.gansys.server.auth;

import com.gansys.auth.SysAuthService;
import com.gansys.auth.SysJwtService;
import com.gansys.auth.SysUnauthenticatedException;
import com.gansys.server.user.AppSettingRepository;
import com.gansys.server.user.SysUserRepository;
import com.gansys.server.user.UserRow;
import com.gansys.server.web.ApiException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * gansys 账号服务：注册（邀请码）、登录、改名、改密。
 * 密码哈希和用户存储只存在独立 gansys 库，业务后端不参与。
 */
@Service
public class AuthService {

    private final SysUserRepository users;
    private final AppSettingRepository settings;
    private final SysJwtService jwtService;
    private final SysAuthService jwtSession;
    private final String fallbackInviteCode;
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    public AuthService(SysUserRepository users,
                       AppSettingRepository settings,
                       SysJwtService jwtService,
                       SysAuthService jwtSession,
                       @Value("${sys.invite-code:}") String fallbackInviteCode) {
        this.users = users;
        this.settings = settings;
        this.jwtService = jwtService;
        this.jwtSession = jwtSession;
        this.fallbackInviteCode = fallbackInviteCode;
    }

    private String currentInviteCode() {
        return settings.findValue("invite_code").orElse(fallbackInviteCode);
    }

    @Transactional
    public UserRow register(RegisterRequest req) {
        String inviteCode = currentInviteCode();
        if (inviteCode == null || inviteCode.isBlank()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "注册未开启（服务端未配置邀请码）");
        }
        if (!inviteCode.equals(req.getInviteCode().trim())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "邀请码不正确");
        }
        String username = req.getUsername().trim();
        if (users.existsByUsername(username)) {
            throw new ApiException(HttpStatus.CONFLICT, "用户名已被占用");
        }
        try {
            return users.insert(username, passwordEncoder.encode(req.getPassword()), "USER");
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "用户名已被占用");
        }
    }

    /** 用户名不存在与密码错误同一提示，避免泄露账号是否存在。 */
    public UserRow authenticate(String username, String password) {
        UserRow user = users.findByUsername(username.trim()).orElse(null);
        if (user == null || user.getPasswordHash() == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "用户名或密码错误");
        }
        return user;
    }

    @Transactional
    public UserRow changeUsername(UserRow current, String newUsername) {
        String name = newUsername.trim();
        if (name.equals(current.getUsername())) {
            return current;
        }
        if (users.existsByUsernameExcludingId(name, current.getId())) {
            throw new ApiException(HttpStatus.CONFLICT, "用户名已被占用");
        }
        try {
            users.updateUsername(current.getId(), name);
        } catch (DuplicateKeyException e) {
            throw new ApiException(HttpStatus.CONFLICT, "用户名已被占用");
        }
        return users.findById(current.getId()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "登录已失效"));
    }

    @Transactional
    public UserRow changePassword(UserRow current, String currentPassword, String newPassword) {
        if (currentPassword == null || !passwordEncoder.matches(currentPassword, current.getPasswordHash())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "当前密码不正确");
        }
        users.updatePasswordHash(current.getId(), passwordEncoder.encode(newPassword));
        return users.findById(current.getId()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "登录已失效"));
    }

    @Transactional
    public UserRow changeAvatar(UserRow current, byte[] avatar) {
        users.updateAvatar(current.getId(), avatar);
        return users.findById(current.getId()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "登录已失效"));
    }

    @Transactional
    public UserRow resetAvatar(UserRow current) {
        users.clearAvatar(current.getId());
        return users.findById(current.getId()).orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "登录已失效"));
    }

    /** 在请求里严格校验 JWT + 用户仍在 + pwv 仍是当前密码版本。 */
    public UserRow requireUser(HttpServletRequest request) {
        SysJwtService.Claims claims = jwtSession.resolveClaims(request)
                .orElseThrow(() -> new SysUnauthenticatedException("登录已失效，请重新登录"));
        UserRow user = users.findById(claims.getUserId()).orElseThrow(
                () -> new SysUnauthenticatedException("登录已失效，请重新登录"));
        if (!jwtService.matchesPasswordVersion(user.toSysUser(), claims)) {
            throw new SysUnauthenticatedException("登录已失效，请重新登录");
        }
        return user;
    }

    public void writeCookie(HttpServletResponse response, UserRow user) {
        jwtSession.writeAuthCookie(response, jwtService.issue(user.toSysUser()));
    }

    public void clearCookie(HttpServletResponse response) {
        jwtSession.clearAuthCookie(response);
    }
}
