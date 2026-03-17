package com.yang.code.controller;

import com.yang.code.common.result.Result;
import com.yang.code.common.utils.EmailUtils;
import com.yang.code.common.utils.JwtUtils;
import com.yang.code.common.utils.SecurityUtils;
import com.yang.code.domain.dto.LoginDTO;
import com.yang.code.domain.dto.RegisterDTO;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.vo.LoginVO;
import com.yang.code.service.AuthService;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.concurrent.TimeUnit;

import static com.yang.code.common.constant.RedisKeyConstants.EMAIL_CODE_TOKEN_PREFIX;

@Slf4j
@RestController
@RequestMapping("/auth")
@Validated // 用于controller中的方法上面的参数校验
public class AuthController {
    @Resource
    private EmailUtils emailUtils;
    @Resource
    private StringRedisTemplate stringRedisTemplate;
    @Resource
    private AuthService authService;
    @Resource
    private JwtUtils jwtUtils;

    // 1.给邮箱发送验证码
    @PostMapping("/send-code")
    public Result<String> sendCode(
            @RequestParam(name = "email") @Email(message = "邮箱格式不正确") String email) {
        // 1.生成6位随机验证码
        String code = RandomStringUtils.randomNumeric(6);
        // 2.把这个验证码存入到redis中 设置过期时间为2min 并且 存入的key的设计：前缀：email 这样子的好处是？
        // 方便以后根据email来查询验证码
        stringRedisTemplate.opsForValue().set(EMAIL_CODE_TOKEN_PREFIX + email, code, 2, TimeUnit.MINUTES);
        // 3.调用EmailUtils.sendVerifyCode(email, code) 发送邮件
        emailUtils.sendVerificationCode(email, code, 2);
        return Result.success("验证码发送成功");
    }

    // 2.登录 接收一个LoginDTO 里面的参数：email,password
    @PostMapping("/login")
    public Result<LoginVO> login(
            @Valid @RequestBody LoginDTO loginDTO) {
        // 把 loginDTO 传递给 service 层，返回脱敏后的 VO
        LoginVO loginVO = authService.login(loginDTO);
        return Result.success("登录成功", loginVO);
    }

    // 3.用户注册
    @PostMapping("/register")
    public Result<String> register(
            @Valid @RequestBody RegisterDTO registerDTO) {
        // 把loginDTO传递给service层 这里不做具体的业务相关逻辑
        authService.register(registerDTO);
        return Result.success("注册成功");
    }

    // 4. 用户登出（需携带有效 Token，否则无法获取当前用户 ID）
    @PostMapping("/logout")
    public Result<String> logout(@RequestHeader(value = "Authorization", required = false) String rawToken) {
        // 从 SecurityContext 里取当前登录用户 ID（无需前端传，Token 里已包含）
        Long userId = SecurityUtils.getCurrentUserId();
        if (userId == null) {
            log.error("用户id为null");
            return Result.fail("未登录或 Token 已过期");
        }

        // 提取当前的 jwtId
        String jwtId = null;
        if (org.springframework.util.StringUtils.hasText(rawToken) && rawToken.startsWith("Bearer ")) {
            String token = rawToken.substring(7).trim();
            jwtId = jwtUtils.getJwtIdFromToken(token);
        }

        if (jwtId == null) {
            return Result.fail("获取用户登录凭证失败");
        }

        authService.logout(userId, jwtId);
        return Result.success("登出成功");
    }

    // 辅助函数：检测邮箱是否已经注册
    @GetMapping("/check-email")
    public Result<Void> checkEmail(@RequestParam(name = "email") @Email(message = "邮箱格式不正确") String email) {
        authService.checkEmail(email);
        return Result.success();
    }

    // 获取用户的相关信息
    @GetMapping("/me")
    public Result<?> me() {
        User currentLoginUser = SecurityUtils.getCurrentLoginUser();
        return Result.success(currentLoginUser);
    }

}
