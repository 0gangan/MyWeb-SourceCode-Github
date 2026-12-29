package com.ganxiangqi.config;

import com.gansys.auth.SysAuthService;
import com.gansys.auth.SysJwtAuthFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * 本服务没有启用 Spring Security 过滤器链，把 sys-core 的 JWT 过滤器注册为普通 servlet filter。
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
