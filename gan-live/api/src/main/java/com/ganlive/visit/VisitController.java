package com.ganlive.visit;

import com.ganlive.visit.dto.VisitRequest;
import com.gansys.user.SysUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 前台访问上报。未登录游客也可以调用；带共享 sys JWT cookie 时自动记到登录用户名下。
 */
@RestController
@RequestMapping("/api/visits")
public class VisitController {

    private final VisitService visitService;

    public VisitController(VisitService visitService) {
        this.visitService = visitService;
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> record(@Valid @RequestBody VisitRequest req,
                                                       HttpServletRequest request,
                                                       Authentication authentication) {
        SysUser user = authentication != null && authentication.getPrincipal() instanceof SysUser u ? u : null;
        visitService.record(req, request, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("ok", true));
    }
}
