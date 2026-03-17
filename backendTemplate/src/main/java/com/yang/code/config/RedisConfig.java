package com.yang.code.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis 序列化配置
 * <p>
 * Spring Boot 默认使用 JDK 序列化（字节码），存入 Redis 的内容不可读且与 Java 强耦合。
 * 本类将 Key 替换为 String 序列化，Value 替换为 JSON 序列化（Jackson），解决以下问题：
 * - Value 可在 Redis 客户端直接查看（可读性）
 * - 解耦序列化格式，便于跨语言读取
 * - 支持 Java 8 日期类型（LocalDateTime 等）的正确序列化
 * </p>
 *
 * @author yang
 */
@Configuration
public class RedisConfig {

    /**
     * 配置自定义 RedisTemplate
     * <ul>
     * <li>Key：StringRedisSerializer（字符串，可读）</li>
     * <li>Value：Jackson2JsonRedisSerializer（JSON 格式）</li>
     * <li>Hash Key / Hash Value 同上</li>
     * </ul>
     *
     * @param factory Redis 连接工厂（由 Spring Boot 自动注入）
     * @return 配置完成的 RedisTemplate
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory factory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(factory);

        // 配置 Jackson ObjectMapper
        ObjectMapper objectMapper = new ObjectMapper();
        // 使所有字段（包括私有字段）可见，而不仅限于 getter
        objectMapper.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        // 开启类型信息，避免反序列化时因缺少类型信息报错
        // NON_FINAL 表示非 final 类才记录类型信息
        objectMapper.activateDefaultTyping(
                LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL,  // 非final类都记录类型
                JsonTypeInfo.As.PROPERTY);  // 类型信息作为JSON字段存储
        // 注册 Java 8 日期时间模块（支持 LocalDateTime 等）
        objectMapper.registerModule(new JavaTimeModule());
        // 禁止将日期序列化为时间戳（始终序列化为字符串）
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

        // 使用 Jackson 序列化器作为 Value 的序列化方式
        Jackson2JsonRedisSerializer<Object> jacksonSerializer =
                new Jackson2JsonRedisSerializer<>(objectMapper,
                Object.class);

        // Key 使用字符串序列化，确保 Redis 中 Key 可读
        StringRedisSerializer stringSerializer = new StringRedisSerializer();

        // 设置普通 Key-Value 的序列化方式
        template.setKeySerializer(stringSerializer);
        template.setValueSerializer(jacksonSerializer);

        // 设置 Hash 结构的序列化方式
        template.setHashKeySerializer(stringSerializer);
        template.setHashValueSerializer(jacksonSerializer);

        // 完成配置初始化
        template.afterPropertiesSet();
        return template;
    }
}
