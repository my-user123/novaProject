package com.yang.code.websocket;

import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.utils.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;

/**
 * WebSocket 握手鉴权拦截器：
 * 支持从 Authorization 或 query(token) 读取 JWT，并写入 userId 到握手属性。
 */
@Component
@RequiredArgsConstructor
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_WS_USER_ID = "WS_USER_ID";

    private final JwtUtils jwtUtils;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request,
                                   ServerHttpResponse response,
                                   WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {
        String token = extractToken(request);
        if (!StringUtils.hasText(token) || !jwtUtils.validateToken(token)) {
            return false;
        }

        Long userId = jwtUtils.getUserIdFromToken(token);
        String jwtId = jwtUtils.getJwtIdFromToken(token);
        if (userId == null || !StringUtils.hasText(jwtId)) {
            return false;
        }

        // 与 HTTP JWT 过滤器保持一致：必须是 Redis 中仍然有效的会话。
        String authKey = RedisKeyConstants.authUserToken(userId, jwtId);
        if (redisTemplate.opsForValue().get(authKey) == null) {
            return false;
        }

        attributes.put(ATTR_WS_USER_ID, userId);
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request,
                               ServerHttpResponse response,
                               WebSocketHandler wsHandler,
                               Exception exception) {
        // no-op
    }

    private String extractToken(ServerHttpRequest request) {
        HttpHeaders headers = request.getHeaders();
        String auth = headers.getFirst(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(auth)) {
            return stripBearer(auth);
        }

        if (request instanceof ServletServerHttpRequest servletServerHttpRequest) {
            HttpServletRequest servletRequest = servletServerHttpRequest.getServletRequest();
            String queryToken = servletRequest.getParameter("token");
            if (StringUtils.hasText(queryToken)) {
                return stripBearer(queryToken);
            }
        }
        return null;
    }

    private String stripBearer(String token) {
        String trimmed = token.trim();
        if (trimmed.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return trimmed.substring(7).trim();
        }
        return trimmed;
    }
}
