package com.yang.code.security.filter;

import cn.hutool.core.util.ObjectUtil;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.utils.JwtUtils;
import com.yang.code.domain.entity.User;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * JWT 认证过滤器
 * <p>
 * 每次请求只执行一次（继承 {@link OncePerRequestFilter}），负责：
 * 1. 从请求头提取 Token
 * 2. 校验 Token 有效性（签名 + 过期时间）
 * 3. 从 Redis 中获取用户信息，写入 SecurityContext
 * </p>
 * 若 Token 不存在或无效，直接放行（交由后续的权限校验拦截）。
 *
 * @author yang
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 请求头名称，从配置文件读取，对应 application.yml 中 jwt.header
     */
    @Value("${jwt.header}")
    private String tokenHeader;

    /**
     * Token 前缀，从配置文件读取，对应 application.yml 中 jwt.prefix
     * 注意：末尾有一个空格（"Bearer "），这是 HTTP 规范要求的，切勿删除
     */
    @Value("${jwt.prefix}")
    private String tokenPrefix;

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {
        System.out.println("经过拦截器");
        // 防止重复认证：当前 SecurityContext 已有认证信息时跳过（短路，避免浪费后续解析）
        if (SecurityContextHolder.getContext().getAuthentication() != null) {
            filterChain.doFilter(request, response);
            return;
        }

        // 从请求头提取原始 Token 字符串
        String rawToken = request.getHeader(tokenHeader);

        // Token 不存在或格式不符，直接放行（未认证状态）
        if (!StringUtils.hasText(rawToken) || !rawToken.startsWith(tokenPrefix)) {
            filterChain.doFilter(request, response);
            return;
        }

        // 去掉 "Bearer " 前缀，获取真正的 JWT 字符串
        String token = rawToken.substring(tokenPrefix.length()).trim();

        // 校验 Token 签名与过期时间
        if (!jwtUtils.validateToken(token)) {
            log.warn("JWT Token 无效，请求路径: {}", request.getRequestURI());
            filterChain.doFilter(request, response);
            return;
        }

        // 从 Token 中解析用户 ID
        Long userId = jwtUtils.getUserIdFromToken(token);
        System.out.println("解析出来的用户id是：" + userId);
        if (userId == null) {
            filterChain.doFilter(request, response);
            return;
        }
        // 提取 jwtId 这个身份证
        String jwtId = jwtUtils.getJwtIdFromToken(token);
        if (jwtId == null) {
            filterChain.doFilter(request, response);
            return;
        }

        // 从 Redis 读取用户信息
        // ⚠️ 重要：Redis 查不到 = 直接放行（不写 SecurityContext）
        // 根据当前的 userId 和 这台设备的 jwtId 精确查询缓存
        String authKey = RedisKeyConstants.authUserToken(userId, jwtId);
        Object cachedUser = redisTemplate.opsForValue().get(authKey);

        if (ObjectUtil.isNull(cachedUser) || !(cachedUser instanceof User user)) {
            log.warn("Redis 中未找到用户缓存，userId: {}，Token 已失效或用户已登出", userId);
            filterChain.doFilter(request, response);
            return;
        }

        // --- 开始无感续签逻辑 ---
        long remainingTime = jwtUtils.getTokenRemainingTime(token);
        // 如果剩余时间小于 2 小时 (2 * 60 * 60 * 1000 毫秒)，则主动生成新 Token 给前端
        if (remainingTime > 0 && remainingTime < 2 * 60 * 60 * 1000L) {
            String newJwtId = UUID.randomUUID().toString().replace("-", "");
            Map<String, Object> claims = new HashMap<>();
            claims.put("username", user.getUsername());
            claims.put("email", user.getEmail());
            String newToken = jwtUtils.generateToken(userId, claims, newJwtId);

            // 将新 Token 写入 Redis 缓存（绝对有效期：2天，这里对应48小时）
            String newAuthKey = RedisKeyConstants.authUserToken(userId, newJwtId);
            redisTemplate.opsForValue().set(newAuthKey, user, 48, TimeUnit.HOURS);

            String sessionSetKey = RedisKeyConstants.authUserSessions(userId);
            redisTemplate.opsForSet().add(sessionSetKey, newJwtId);
            redisTemplate.expire(sessionSetKey, 7, TimeUnit.DAYS);

            // 将新 Token 放入响应头暴露给前端（并设置 Exposed Headers 使前端可用）
            response.setHeader("Access-Control-Expose-Headers", "New-Token");
            response.setHeader("New-Token", newToken);

            log.info("Token 离过期不足2小时，已为用户 {} 生成新 Token 进行无感续签", userId);
        }
        // --- 结束无感续签逻辑 ---


        // 1. 使用三参数构造器：principal（当前用户）、credentials（凭据，JWT 场景置 null）、authorities（权限集合）
        // 三参数构造器会在内部调用 super.setAuthenticated(true)，标记为「已认证」状态。

        // 构建一个权限集合
        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(user.getRole() + ""));
        UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                /* principal */ user, // 用户主体，可通过 SecurityUtils.getCurrentLoginUser() 取出
                /* credentials */ null, // JWT 模式中密码无需二次传递，置 null
                /* authorities */ authorities // 权限集合，用于后续 @PreAuthorize 等鉴权判断
        );

        // 2. 通过 setter 注入请求元数据（客户端 IP、SessionId 等），方便审计日志溯源
        // WebAuthenticationDetailsSource 从 HttpServletRequest 中提取这些信息
        WebAuthenticationDetailsSource detailsSource = new WebAuthenticationDetailsSource();
        authToken.setDetails(detailsSource.buildDetails(request));

        // 3. 将构建好的认证对象存入当前线程的 SecurityContext
        SecurityContextHolder.getContext().setAuthentication(authToken);

        filterChain.doFilter(request, response);
    }
}
