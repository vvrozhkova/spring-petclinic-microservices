package org.springframework.samples.petclinic.realtime.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.samples.petclinic.realtime.web.BearerTokenHandshakeInterceptor;
import org.springframework.samples.petclinic.realtime.web.ScheduleWebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
class WebSocketConfig implements WebSocketConfigurer {

    private final ScheduleWebSocketHandler handler;
    private final RealtimeProperties properties;
    private final BearerTokenHandshakeInterceptor handshakeInterceptor;

    WebSocketConfig(
        ScheduleWebSocketHandler handler,
        RealtimeProperties properties,
        BearerTokenHandshakeInterceptor handshakeInterceptor) {
        this.handler = handler;
        this.properties = properties;
        this.handshakeInterceptor = handshakeInterceptor;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(handler, "/ws")
            .addInterceptors(handshakeInterceptor)
            .setAllowedOriginPatterns(properties.originPatterns());
    }
}
