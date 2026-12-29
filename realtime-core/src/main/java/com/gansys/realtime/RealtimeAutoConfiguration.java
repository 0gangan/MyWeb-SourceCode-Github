package com.gansys.realtime;

import com.gansys.autoconfigure.SysAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * realtime-core 自动配置：业务应用依赖本库即自动获得统一 STOMP 端点 / JWT 握手鉴权 /
 * SysPrincipal / RealtimePublisher / 连接注册表 / 授权守卫。
 */
@AutoConfiguration(after = SysAutoConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass({SimpMessagingTemplate.class, WebSocketMessageBrokerConfigurer.class})
@EnableConfigurationProperties(RealtimeProperties.class)
@Import(RealtimeWebSocketConfig.class)
public class RealtimeAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(RealtimePublisher.class)
    public RealtimePublisher realtimePublisher(SimpMessagingTemplate messagingTemplate) {
        return new SimpRealtimePublisher(messagingTemplate);
    }

    @Bean
    @ConditionalOnMissingBean(RealtimeSessionRegistry.class)
    public RealtimeSessionRegistry realtimeSessionRegistry() {
        return new InMemoryRealtimeSessionRegistry();
    }
}
