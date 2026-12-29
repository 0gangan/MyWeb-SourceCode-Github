package com.awalong.config;

import com.gansys.auth.SysAuthService;
import com.gansys.auth.SysJwtAuthFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/**
 * avalon 没有 Spring Security 过滤器链，这里把 sys-core 的 JWT 过滤器作为普通 servlet filter 注册。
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
