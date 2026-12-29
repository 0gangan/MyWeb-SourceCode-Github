package com.ganlive.config;

import com.gansys.auth.SysAuthService;
import com.gansys.auth.SysJwtAuthFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.nio.charset.StandardCharsets;

/**
 * Spring Security 配置（sys 统一用户系统 · JWT 版）。
 *
 * <p>登录态来自独立 sys-server 签发的 JWT（HttpOnly cookie gansys_token），
 * 本服务无状态验签、不创建 session；由 SysJwtAuthFilter 验签。</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final SysAuthService sysAuthService;

    public SecurityConfig(SysAuthService sysAuthService) {
        this.sysAuthService = sysAuthService;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        SysJwtAuthFilter jwtAuthFilter = new SysJwtAuthFilter(sysAuthService);
        http
            // JSON API + 同源 HttpOnly cookie；CSRF 关闭（SameSite=Lax 兜底）
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/health").permitAll()
                // 认证接口已整体迁到独立 sys-server（/api/sys/auth/** 由网关转发）
                // 前台访问统计上报：匿名游客允许；带有效 JWT 时过滤器仍会识别登录用户
                .requestMatchers(HttpMethod.POST, "/api/visits").permitAll()
                // RTMP 回调只在 Docker 内网可达
                .requestMatchers("/internal/**").permitAll()
                // STOMP WebSocket 握手也要求登录（浏览器带 JWT cookie）
                .requestMatchers("/ws").authenticated()
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll()
            )
            .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, e) -> {
                // 未登录统一 401 JSON，前端据此跳登录页
                response.setStatus(401);
                response.setContentType("application/json;charset=UTF-8");
                response.getOutputStream().write("{\"message\":\"未登录\"}".getBytes(StandardCharsets.UTF_8));
            }))
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
