package com.yang.code.common.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

/**
 * JWT 工具类
 * <p>
 * 提供 JWT Token 的生成、解析与校验功能。
 * 配置项位于 application.yml 的 jwt 节点：
 * - jwt.secret ：签名密钥（建议 256 位以上）
 * - jwt.expiration：Token 有效期（毫秒）
 * </p>
 *
 * @author yang
 */
@Slf4j
@Component
public class JwtUtils {

    /**
     * JWT 签名密钥，从配置文件注入
     */
    @Value("${jwt.secret}")
    private String secret;

    /**
     * Token 有效期（毫秒），从配置文件注入
     */
    @Value("${jwt.expiration}")
    private long expiration;

    /**
     * 获取签名用的 SecretKey 对象
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * 生成 JWT Token
     *
     * @param userId 用户 ID（作为 subject 存储）
     * @param claims 额外的自定义载荷（可为空）
     * @param jwtId  Token的唯一身份证 (jti)
     * @return 生成的 JWT 字符串
     */
    public String generateToken(Long userId, Map<String, Object> claims, String jwtId) {
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + expiration);

        var builder = Jwts.builder()
                // JWT的唯一标识 ID
                .id(jwtId)
                // JWT 的 subject 字段，通常存储用户唯一标识
                .subject(String.valueOf(userId))
                // 签发时间
                .issuedAt(now)
                // 过期时间
                .expiration(expiryDate)
                // 使用 HMAC-SHA256 签名
                .signWith(getSigningKey());

        // 追加自定义载荷（如角色信息）
        if (claims != null && !claims.isEmpty()) {
            builder.claims(claims);
        }

        return builder.compact();
    }

    /**
     * 从 Token 中解析所有 Claims（载荷内容） 包括subject 和 自定义声明
     * 
     * @param token JWT 字符串
     * @return 包含 subject 在内的全部载荷，解析失败（签名错误/已过期）时返回 null
     *         使用：claims.getSubject()等方法
     *         自定义声明：claims.get("key", Type.class)
     */
    public Claims parseToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("JWT 解析失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 从 Token 中提取用户 ID
     *
     * @param token JWT 字符串
     * @return 用户 ID，Token 无效时返回 null
     */
    public Long getUserIdFromToken(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return null;
        }
        try {
            return Long.parseLong(claims.getSubject());
        } catch (NumberFormatException e) {
            log.warn("userId 解析失败，subject 格式不正确");
            return null;
        }
    }

    /**
     * 从 Token 中提取 jwtId (jti声明)
     *
     * @param token JWT 字符串
     * @return jti 字符串，Token 无效时返回 null
     */
    public String getJwtIdFromToken(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return null;
        }
        return claims.getId();
    }

    /**
     * 校验 Token 是否有效（未过期且签名正确）
     *
     * @param token JWT 字符串
     * @return true 表示有效
     */
    public boolean validateToken(String token) {
        return parseToken(token) != null;
    }

    /**
     * 判断 Token 是否已过期
     *
     * @param token JWT 字符串
     * @return true 表示已过期或无效
     */
    public boolean isTokenExpired(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return true;
        }
        return claims.getExpiration().before(new Date());
    }

    /**
     * 获取 Token 的剩余有效时间（毫秒）
     * <p>
     * 常见用途：
     * <ul>
     * <li>自动续签：剩余时间低于阈值（如 1 小时）时为用户刷新 Token</li>
     * <li>写入 Redis 时同步设置 TTL，保证缓存与 Token 同步过期</li>
     * </ul>
     * </p>
     *
     * @param token JWT 字符串
     * @return 剩余毫秒数；Token 无效或已过期返回 0；尚未到期返回正数
     */
    public long getTokenRemainingTime(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            // Token 无效（签名错误等），视为 0
            return 0L;
        }
        // 过期时间戳 - 当前时间戳 = 剩余毫秒数
        long remaining = claims.getExpiration().getTime() - System.currentTimeMillis();
        // 已过期则返回 0，避免返回负数给调用方造成困惑
        return Math.max(remaining, 0L);
    }
}
