package com.yang.code.config;

import com.yang.code.security.filter.JwtAuthenticationFilter;
import com.yang.code.security.handle.AccessDeniedHandlerImpl;
import com.yang.code.security.handle.AuthenticationEntryPointImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Spring Security 核心配置类
 * <p>
 * 基于 Spring Boot 3.x + Spring Security 6.x 的无状态 JWT 认证配置：
 * - 禁用 CSRF（前后端分离项目使用 JWT，不依赖 Session）
 * - 配置无状态 Session（STATELESS）
 * - 定义白名单（公开接口）和鉴权规则
 * - 注册 JWT 过滤器、认证失败处理器与权限不足处理器
 * - 开启方法级别权限控制（{@code @PreAuthorize}）
 * </p>
 *
 * @author yang
 */
@Configuration
@EnableWebSecurity
// 开启方法级权限注解支持（如 @PreAuthorize("hasRole('ADMIN')")）
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    // 自定义JWT令牌过滤器
    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    // 认证失败处理器 针对“所有【认证】失败”的总关口
    private final AuthenticationEntryPointImpl authenticationEntryPoint;
    // 权限不足处理器
    private final AccessDeniedHandlerImpl accessDeniedHandler;

    /**
     * 不需要认证即可访问的白名单接口
     * TODO 1: 根据实际项目增删公开接口路径
     */
    private static final String[] WHITE_LIST = {
            // 登录/注册相关接口
            "/auth/login",
            "/auth/register",
            "/auth/check-email",
            "/auth/send-code",
            // 公开浏览接口（未登录用户也可访问）
            "/categories",
            "/article/list",
            "/article/detail",
            "/comment/list",
            "/comment/sub",
            "/workspace/user/**",
                "/user/profile",
            "/ws/**",
            // 静态资源（浏览器自动请求，不需要拦截）
            "/favicon.ico"
    };

    /**
     * 配置安全过滤链（Spring Security 6.x 新风格）
     *
     * @param http HttpSecurity 构建器
     * @return 构建完成的 SecurityFilterChain
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 禁用 CSRF 防护（前后端分离 + JWT 不需要 CSRF Token）
                .csrf(AbstractHttpConfigurer::disable)

                // 禁用 HttpBasic 认证（不使用浏览器弹框认证）
                .httpBasic(AbstractHttpConfigurer::disable)

                // 禁用默认 Form 表单登录
                .formLogin(AbstractHttpConfigurer::disable)

                // 设置为无状态 Session（不创建、不使用 HttpSession）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))

                // 配置接口权限规则
                .authorizeHttpRequests(auth -> auth
                        // 白名单接口放行
                        .requestMatchers(WHITE_LIST).permitAll()
                        // 🌟🌟🌟 放行 Swagger 相关的接口文档路径
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                        // TODO 2: 可在此添加特定角色才能访问的接口规则，例如：管理员端
                        // .requestMatchers("/admin/**").hasRole("ADMIN")
                        // 其余所有接口需认证后才能访问
                        .anyRequest().authenticated())

                // 配置异常处理器
                .exceptionHandling(exception -> exception
                        // 未认证处理（401）
                        .authenticationEntryPoint(authenticationEntryPoint)
                        // 权限不足处理（403）
                        .accessDeniedHandler(accessDeniedHandler))

                // 在 UsernamePasswordAuthenticationFilter 之前插入 JWT 过滤器
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * 密码编码器：使用 BCrypt 哈希算法（强度 10）
     * 注入到 Spring 容器后，可在 Service 层通过 @Autowired 使用
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * AuthenticationManager：用于在登录接口中手动触发认证流程
     *
     * @param config 认证配置（由 Spring Boot 自动装配）
     */
    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }
}
