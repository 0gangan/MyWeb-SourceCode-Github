package com.gansys.autoconfigure;

import com.gansys.auth.SysAuthService;
import com.gansys.auth.SysJwtService;
import com.gansys.config.SysProperties;
import com.gansys.user.HttpSysDirectoryClient;
import com.gansys.user.SysDirectory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * sys-core 自动配置：业务应用只需依赖 sys-core 并配置 sys.jwt.* 与 sys.server-url / sys.internal-key。
 *
 * <p>核心库只负责无状态 JWT 验签、cookie 与当前用户解析；用户数据的增删改查全部在独立
 * sys-server 中，本地不再注册任何数据库 Mapper 或认证 Controller。</p>
 */
@AutoConfiguration
@EnableConfigurationProperties(SysProperties.class)
public class SysAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public SysJwtService sysJwtService(SysProperties properties) {
        return new SysJwtService(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public SysDirectory sysDirectory(SysProperties properties) {
        return new HttpSysDirectoryClient(properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public SysAuthService sysAuthService(SysDirectory directory, SysJwtService sysJwtService,
                                         SysProperties properties) {
        return new SysAuthService(directory, sysJwtService, properties);
    }
}
