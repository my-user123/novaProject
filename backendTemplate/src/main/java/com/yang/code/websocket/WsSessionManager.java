package com.yang.code.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理在线 WebSocket 会话的管家。
 * 核心作用：在服务器内存中维护一个“在线用户花名册”，让系统随时知道谁在线，并能主动踢人。
 */
@Slf4j
@Component
public class WsSessionManager {

    /**
     * 核心数据结构：在线用户路由表 (Key: userId, Value: 该用户绑定的所有 WebSocket 连接)
     * * 1. 为什么用 ConcurrentHashMap？
     * - 因为 WebSocket 连接的建立和断开是高并发的，必须保证线程安全。
     * 2. 为什么 Value 是 Set<WebSocketSession> 而不是单个 Session？
     * - 为了支持【多端登录】！比如张三 (userId=1001) 同时在电脑浏览器和手机 App 上登录了，
     * 那么这个 Set 里面就会有两个 Session。发通知时，这两端都要推。
     */
    private final ConcurrentHashMap<String, Set<WebSocketSession>> userSessions
            = new ConcurrentHashMap<>();

    /**
     * 上线登记 (用户刚连上 WebSocket 时调用)
     * * @param session 当前建立的 WebSocket 会话
     */
    public void register(WebSocketSession session) {
        // 安全校验：没连上或者没授权的用户，直接忽略
        if (session == null || session.getPrincipal() == null) {
            return;
        }

        // 从连接的 Principal 中获取当前用户的唯一标识 (通常是 userId)
        String userId = session.getPrincipal().getName();

        // 如果这个 userId 是第一次登录，就帮他新建一个并发安全的 Set，然后把 session 放进去；
        // 如果他已经在别的设备登录过了，就直接把新的 session 追加到现有的 Set 里。
        userSessions.computeIfAbsent(userId, key -> ConcurrentHashMap.newKeySet()).add(session);
        log.info("用户上线登记成功: userId={}, 当前总连接数: {}", userId, userSessions.get(userId).size());
    }

    /**
     * 下线注销 (用户断网、关网页或退出登录时调用)
     * * @param session 即将断开的 WebSocket 会话
     */
    public void unregister(WebSocketSession session) {
        if (session == null || session.getPrincipal() == null) {
            return;
        }

        String userId = session.getPrincipal().getName();
        Set<WebSocketSession> sessions = userSessions.get(userId);

        // 如果根本没这个人的记录，直接返回
        if (sessions == null) {
            return;
        }

        // 从该名下的集合中移除掉这个断开的连接
        sessions.remove(session);

        // 关键一步：如果移除后发现这个集合空了（说明手机电脑全退出了），就把这个人从花名册里彻底抹除，防止内存泄漏
        if (sessions.isEmpty()) {
            userSessions.remove(userId);
            log.info("用户所有设备均已下线, 彻底清理缓存: userId={}", userId);
        }
    }

    /**
     * 管理员操作：主动强制断开某个用户的所有 WS 会话 (踢人下线)
     * 场景：用户被封号、在另一台设备修改了密码等。
     * * @param userId 要踢下线的用户 ID
     */
    public void disconnectUser(Long userId) {
        if (userId == null) {
            return;
        }
        String key = String.valueOf(userId);

        // 把这个人从花名册里揪出来，并且同时从 Map 中删掉
        Set<WebSocketSession> sessions = userSessions.remove(key);

        if (sessions == null || sessions.isEmpty()) {
            return;
        }

        // 遍历他所有的设备连接，挨个掐断
        for (WebSocketSession session : sessions) {
            try {
                if (session.isOpen()) {
                    session.close(); // 强制关闭底层 TCP 连接
                }
            } catch (IOException e) {
                log.warn("强制关闭 WS 会话失败, userId={}, sessionId={}", userId, session.getId(), e);
            }
        }
    }
}