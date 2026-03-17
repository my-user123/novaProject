package com.yang.code.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.yang.code.common.constant.RedisKeyConstants;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.utils.JwtUtils;
import com.yang.code.domain.dto.LoginDTO;
import com.yang.code.domain.dto.RegisterDTO;
import com.yang.code.domain.entity.User;
import com.yang.code.domain.entity.UserStat;
import com.yang.code.domain.vo.LoginVO;
import com.yang.code.mapper.UserMapper;
import com.yang.code.mapper.UserStatMapper;
import com.yang.code.security.service.LoginUser;
import com.yang.code.service.AuthService;
import com.yang.code.websocket.WsSessionManager;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static com.yang.code.common.constant.RedisKeyConstants.EMAIL_CODE_TOKEN_PREFIX;

@Service
public class AuthServiceImpl implements AuthService {

    @Resource
    private RedisTemplate<String, Object> redisTemplate;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private AuthenticationManager authenticationManager;

    @Resource
    private JwtUtils jwtUtils;
    @Resource
    private UserMapper userMapper;
    @Resource
    private UserStatMapper userStatMapper;
    @Resource
    private PasswordEncoder passwordEncoder;

    @Resource
    private WsSessionManager wsSessionManager;

    @Value("${jwt.expiration}")
    private Long expireTime;

    @Override
    public LoginVO login(LoginDTO loginDTO) {
        String email = loginDTO.getEmail();
        String password = loginDTO.getPassword();
        // 3.在springSecurity的框架下 手动的去调用/唤醒Filter
        UsernamePasswordAuthenticationToken usernamePasswordAuthenticationToken = new UsernamePasswordAuthenticationToken(
                email, password);
        Authentication authenticate;
        try {
            authenticate = authenticationManager.authenticate(usernamePasswordAuthenticationToken);
        } catch (Exception e) {
            throw new CustomException("邮箱或密码错误");
        }
        Object principal = authenticate.getPrincipal();
        // 安全校验：判空 + 类型判断并自动强转赋值给 loginUser 变量
        if (ObjectUtil.isNull(principal) || !(principal instanceof LoginUser currentLoginUser)) {
            // 2. 走到这里说明认证通过了，但数据类型不对，属于后端代码逻辑问题
            throw new CustomException("系统异常：获取登录用户信息失败");
        }
        // 到这里拿到了登录用户信息，构建 LoginVO 返回给前端
        // token的过期时间
        long expiresAt = System.currentTimeMillis() + expireTime;

        // 构建 token（可按需往 claims 里加额外字段）
        Map<String, Object> claims = new HashMap<>();
        claims.put("username", currentLoginUser.getUsername());
        claims.put("email", currentLoginUser.getUser().getEmail());

        // 为本次登录生成一个唯一的 JWT ID (jti)
        String jwtId = UUID.randomUUID().toString().replace("-", "");
        String token = jwtUtils.generateToken(currentLoginUser.getUserId(), claims, jwtId);

        // 把脱敏后的用户信息缓存到专用的 auth token Key 下，TTL 与 token 一致（1天）
        String authKey = RedisKeyConstants.authUserToken(currentLoginUser.getUserId(), jwtId);
        User userToCache = currentLoginUser.getUser();
        userToCache.setPassword(null); // 密码hash不需要缓存
        userToCache.setDeleted(null); // 逻辑删除字段无意义
        redisTemplate.opsForValue().set(authKey, userToCache, 24, TimeUnit.HOURS);

        // 将本次生成的 jwtId 加入到用户的在线 Sessions 集合中
        String sessionSetKey = RedisKeyConstants.authUserSessions(currentLoginUser.getUserId());
        redisTemplate.opsForSet().add(sessionSetKey, jwtId);
        // 兜底设置：给集合set 整体延续7天过期时间，防止死号僵尸Key
        redisTemplate.expire(sessionSetKey, 7, TimeUnit.DAYS);
        // 组装脱敏 VO 返回（不含 password 等敏感字段）
        return LoginVO.builder()
                .token(token)
                .expiresAt(expiresAt)
                .userId(currentLoginUser.getUserId())
                .username(currentLoginUser.getUsername())
                .avatar(currentLoginUser.getUser().getAvatar())
                .email(currentLoginUser.getUser().getEmail())
                .role(currentLoginUser.getUser().getRole())
                .build();
    }

    @Override
    @Transactional(rollbackFor = Exception.class) // 多张表写操作，出错全部回滚
    public void register(RegisterDTO registerDTO) {
        String email = registerDTO.getEmail();
        String password = registerDTO.getPassword();
        String confirmPassword = registerDTO.getConfirmPassword();
        String code = registerDTO.getCode();

        // 1. 两次密码是否一致
        if (!password.equals(confirmPassword)) {
            throw new CustomException("两次输入的密码不一致");
        }

        // 2. 检查邮箱是否已被注册（防止重复注册）
        checkEmail(email);

        // 3. 校验邮箱验证码（校验通过后自动删除 Redis 里的 key，防止复用）
        checkCode(email, code);

        // 4. 写 user 表（密码加密后存库，绝对不能存明文！）
        User user = new User();
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(password)); // BCrypt 加密
        user.setUsername(email.split("@")[0]); // 默认用户名 = 邮箱前缀
        // todo 后续给所有用户上传一个默认的头像
        user.setAvatar(null);
        // 默认是空
        user.setBio(null);
        userMapper.insert(user);

        // 5. 写 user_stat 表（初始化统计行，粉丝/关注/文章/互关数均为 0）
        UserStat stat = new UserStat();
        // 主键回显
        stat.setUserId(user.getId());
        userStatMapper.insert(stat);
    }

    // 辅助函数 检查当前邮箱是否已经被注册
    @Override
    public void checkEmail(String email) {
        User user = userMapper.selectByEmail(email);
        if (!ObjectUtil.isNull(user)) {
            // 已经被注册 直接抛出错误
            throw new CustomException("邮箱已经被注册");
        }
    }

    @Override
    public void logout(Long userId, String jwtId) {
        // 1. 删除 Redis 中针对这台设备(这个 Token)的专属缓存
        String authKey = RedisKeyConstants.authUserToken(userId, jwtId);
        redisTemplate.delete(authKey);

        // 2. 将这台设备的 token 从该用户的 Session 集合中剥离
        String sessionSetKey = RedisKeyConstants.authUserSessions(userId);
        redisTemplate.opsForSet().remove(sessionSetKey, jwtId);

        // 3. 主动断开该用户已建立的 WS 长连接（立即生效，不依赖前端主动断开）
        wsSessionManager.disconnectUser(userId);

        // 4. 清空当前请求线程的 SecurityContext
        // 原因：JWT 是无状态的，后续请求本身就会重新经过 Filter 校验，
        SecurityContextHolder.clearContext();
    }

    // 通用的函数：比较验证码
    private void checkCode(String email, String code) {
        String codeRedisKey = EMAIL_CODE_TOKEN_PREFIX + email;
        // 存和取 都用相同的stringRedisTemplate
        String validCode = stringRedisTemplate.opsForValue().get(codeRedisKey);
        if (!StringUtils.hasText(validCode)) {
            throw new CustomException("验证码已过期");
        }
        // 2.2 验证码没过期 比较用户输入的验证码是否正确
        if (!validCode.equals(code)) {
            throw new CustomException("验证码不正确");
        }
        // 2.3 验证码正确 应该去redis里面删除验证码
        redisTemplate.delete(codeRedisKey);
    }

}
