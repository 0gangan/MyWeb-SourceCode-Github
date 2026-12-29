package com.ganlive.visit;

import com.ganlive.visit.dto.VisitRequest;
import com.ganlive.visit.mapper.VisitMapper;
import com.gansys.user.SysUser;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * 记录页面访问：补齐可信的 IP、登录用户与 UA 分类。
 */
@Service
public class VisitService {

    private final VisitMapper visitMapper;

    public VisitService(VisitMapper visitMapper) {
        this.visitMapper = visitMapper;
    }

    public void record(VisitRequest req, HttpServletRequest request, SysUser user) {
        String userAgent = limit(request.getHeader("User-Agent"), 512);
        String ip = clientIp(request);
        visitMapper.insert(
                limit(req.getVisitorId(), 64),
                user == null ? null : user.getId(),
                normalizePath(req.getPath()),
                limit(req.getTitle(), 200),
                limit(req.getReferrer(), 512),
                ip,
                deviceType(userAgent),
                os(userAgent),
                browser(userAgent),
                userAgent
        );
    }

    /**
     * 只信任本机（nginx）转发的 X-Real-IP；直连请求一律用 remoteAddr，防止公网伪造。
     * API 端口只绑 127.0.0.1，正常流量都会带上 nginx 设置的 X-Real-IP。
     */
    private static String clientIp(HttpServletRequest request) {
        String remote = cleanIp(request.getRemoteAddr());
        if (isLocalProxy(remote)) {
            String real = cleanIp(request.getHeader("X-Real-IP"));
            if (!real.isEmpty()) return real;
        }
        return remote;
    }

    private static boolean isLocalProxy(String ip) {
        return ip.equals("127.0.0.1") || ip.equals("::1")
                || ip.equals("0:0:0:0:0:0:0:1")
                || ip.matches("^172\\.(1[6-9]|2\\d|3[01])\\..*");
    }

    private static String cleanIp(String raw) {
        String ip = raw == null ? "" : raw.trim();
        if (ip.startsWith("::ffff:")) ip = ip.substring(7);
        if (ip.length() > 45) ip = ip.substring(0, 45);
        return ip;
    }

    private static String normalizePath(String raw) {
        String path = raw == null ? "" : raw.strip();
        int cut = path.length();
        int q = path.indexOf('?');
        if (q >= 0) cut = Math.min(cut, q);
        int h = path.indexOf('#');
        if (h >= 0) cut = Math.min(cut, h);
        path = limit(path.substring(0, cut), 255);
        if (!path.startsWith("/")) path = "/" + path;
        return path;
    }

    private static String deviceType(String ua) {
        String s = ua.toLowerCase(Locale.ROOT);
        if (s.isBlank()) return "unknown";
        if (containsAny(s, "bot", "spider", "crawler", "slurp", "bingpreview", "headlesschrome",
                "curl/", "wget/", "python-requests")) return "bot";
        if (containsAny(s, "ipad", "tablet", "playbook", "silk/")) return "tablet";
        if (containsAny(s, "mobi", "iphone", "ipod", "android")) return "mobile";
        if (containsAny(s, "windows", "macintosh", "mac os x", "cros", "linux", "x11")) return "desktop";
        return "other";
    }

    private static String os(String ua) {
        String s = ua.toLowerCase(Locale.ROOT);
        if (s.contains("windows")) return "Windows";
        if (s.contains("android")) return "Android";
        if (containsAny(s, "iphone", "ipad", "ipod")) return "iOS";
        if (containsAny(s, "mac os x", "macintosh")) return "macOS";
        if (s.contains("cros")) return "ChromeOS";
        if (s.contains("linux")) return "Linux";
        return "其他";
    }

    private static String browser(String ua) {
        String s = ua.toLowerCase(Locale.ROOT);
        if (s.isBlank()) return "未知";
        if (s.contains("micromessenger")) return "微信";
        if (s.contains("mqqbrowser") || s.contains("qqbrowser")) return "QQ 浏览器";
        if (s.contains("edg/") || s.contains("edge/")) return "Edge";
        if (s.contains("opr/") || s.contains("opera")) return "Opera";
        if (containsAny(s, "firefox/", "fxios/")) return "Firefox";
        if (containsAny(s, "chrome/", "crios/", "headlesschrome/")) return "Chrome";
        if (s.contains("safari/")) return "Safari";
        return "其他";
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String needle : needles) {
            if (haystack.contains(needle)) return true;
        }
        return false;
    }

    /** 去除控制字符、首尾空白，并按 Unicode 码点截断，避免切坏 emoji 代理对。 */
    private static String limit(String raw, int max) {
        if (raw == null) return "";
        String s = raw.replaceAll("\\p{Cntrl}", " ").strip();
        if (s.codePointCount(0, s.length()) <= max) return s;
        return s.substring(0, s.offsetByCodePoints(0, max));
    }
}
