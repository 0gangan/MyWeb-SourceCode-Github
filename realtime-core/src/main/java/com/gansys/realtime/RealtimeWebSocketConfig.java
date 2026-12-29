package com.gansys.realtime;

import com.gansys.auth.SysAuthService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

import java.util.List;

/**
 * 统一的 STOMP over WebSocket 配置（所有业务共用）。
 *
 * <p>各业务只需依赖 realtime-core，不再自己写 @EnableWebSocketMessageBroker / 握手拦截器 /
 * Principal 处理器。业务仍然自己决定 destination 命名与消息体。</p>
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSocketMessageBroker
public class RealtimeWebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final RealtimeProperties properties;
    private final SysAuthService sysAuthService;
    private final ObjectProvider<RealtimeAuthorizer> authorizers;

    public RealtimeWebSocketConfig(RealtimeProperties properties, SysAuthService sysAuthService,
                                   ObjectProvider<RealtimeAuthorizer> authorizers) {
        this.properties = properties;
        this.sysAuthService = sysAuthService;
        this.authorizers = authorizers;
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint(properties.getEndpoint())
                .setAllowedOriginPatterns(properties.getAllowedOriginPatterns())
                .addInterceptors(new SysJwtHandshakeInterceptor(sysAuthService))
                .setHandshakeHandler(new SysPrincipalHandshakeHandler());
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker(properties.getBrokerDestinations());
        registry.setApplicationDestinationPrefixes(properties.getApplicationDestinationPrefix());
        registry.setUserDestinationPrefix(properties.getUserDestinationPrefix());
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        List<RealtimeAuthorizer> list = authorizers.orderedStream().toList();
        registration.interceptors(
                new RealtimeAuthorizationInterceptor(list, properties.getApplicationDestinationPrefix()));
    }
}
