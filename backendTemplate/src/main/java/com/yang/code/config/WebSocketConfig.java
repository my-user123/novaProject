package com.yang.code.config;

import com.yang.code.websocket.JwtHandshakeInterceptor;
import com.yang.code.websocket.StompPrincipal;
import com.yang.code.websocket.WsSessionManager;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.handler.WebSocketHandlerDecorator;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

import java.security.Principal;
import java.util.Map;

/**
 * STOMP WebSocket 最小配置。
 *
 * 这里的“最小配置”指：
 * 1. 只保留当前业务跑通实时通知所需的最基础能力；
 * 2. 不引入外部 Broker（如 RabbitMQ STOMP Relay）、不做集群会话同步；
 * 3. 不做复杂通道鉴权规则与消息持久化，只负责连接、路由前缀和用户标识绑定。
 *
 * 当前目标是先打通：
 * 客户端连接 -> 握手鉴权 -> 订阅用户队列 -> 服务端推送通知。
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final JwtHandshakeInterceptor jwtHandshakeInterceptor;
    private final WsSessionManager wsSessionManager;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // 暴露 WebSocket 握手端点 /ws
        // - setAllowedOriginPatterns("*")：开发阶段放开跨域，后续可按域名收紧
        // - addInterceptors(jwtHandshakeInterceptor)：握手时做 JWT 校验并提取 userId
        // - setHandshakeHandler(...)：把 userId 绑定为 STOMP Principal，供 convertAndSendToUser 使用
        registry.addEndpoint("/ws")
                .setAllowedOriginPatterns("*")
                .addInterceptors(jwtHandshakeInterceptor)
                .setHandshakeHandler(new DefaultHandshakeHandler() {
                    @Override
                    protected Principal determineUser(org.springframework.http.server.ServerHttpRequest request,
                                                      WebSocketHandler wsHandler,
                                                      Map<String, Object> attributes) {
                        Object userId = attributes.get(JwtHandshakeInterceptor.ATTR_WS_USER_ID);
                        return new StompPrincipal(String.valueOf(userId));
                    }
                });
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        // 内置简单消息代理：
        // /topic 用于群播，/queue 用于点对点队列。
        // 单机最小方案下，用内置 simple broker 即可。
        registry.enableSimpleBroker("/topic", "/queue");

        // 用户目的地前缀：服务端发给某个用户时走 /user 前缀
        // 例如 convertAndSendToUser(userId, "/queue/interaction-notifications", payload)
        registry.setUserDestinationPrefix("/user");

        // 应用入站前缀：客户端发到 /app/** 的消息会进入 @MessageMapping 处理器
        registry.setApplicationDestinationPrefixes("/app");
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registry) {
        // 记录每条连接的 session，支持 logout 时按 userId 主动断连。
        registry.addDecoratorFactory(handler -> new WebSocketHandlerDecorator(handler) {
            @Override
            public void afterConnectionEstablished(WebSocketSession session) throws Exception {
                wsSessionManager.register(session);
                super.afterConnectionEstablished(session);
            }

            @Override
            public void afterConnectionClosed(WebSocketSession session,
                                              org.springframework.web.socket.CloseStatus closeStatus)
                    throws Exception {
                wsSessionManager.unregister(session);
                super.afterConnectionClosed(session, closeStatus);
            }
        });
    }
}
