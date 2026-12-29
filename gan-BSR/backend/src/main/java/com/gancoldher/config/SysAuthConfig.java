package com.gancoldher.config;

import com.gansys.auth.SysAuthService;
import com.gansys.auth.SysJwtAuthFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 本服务不启用 Spring Security 过滤器链；把 sys-core 的 JWT 验签过滤器注册为普通 servlet filter。
 * 房间接口在 Controller 中显式调用 SysAuthService.currentUser()，不信任客户端传入的用户 ID。
 */
@Configuration
public class SysAuthConfig {

    @Bean
    public FilterRegistrationBean<SysJwtAuthFilter> sysJwtAuthFilter(SysAuthService sysAuthService) {
        FilterRegistrationBean<SysJwtAuthFilter> registration =
                new FilterRegistrationBean<>(new SysJwtAuthFilter(sysAuthService));
        registration.addUrlPatterns("/*");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);
        registration.setName("sysJwtAuthFilter");
        return registration;
    }
}
