package com.yang.code.security.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.entity.User;
import com.yang.code.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Spring Security 用户信息加载服务实现
 * <p>
 * Spring Security 在执行用户名/密码认证时，会自动回调此方法，
 * 从数据库中查询用户信息并封装为 {@link LoginUser} 返回给认证管理器。
 * </p>
 *
 * @author yang
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserDetailsServiceImpl implements UserDetailsService {

    private final UserMapper userMapper;

    /**
     * 根据邮箱从数据库加载用户 作为数据源 数据的源头 返回最正宗的数据即可！！
     * 所以在这里我们不需要手动的进行密码校验 （Spring Security 认证回调）
     * @param email 邮箱（由登录请求提供）
     * @return 封装好的 {@link LoginUser}（含用户实体 + 权限集合）
     * @throws UsernameNotFoundException 用户名不存在时抛出
     */
    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        // 根据邮箱查找数据库
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getEmail, email);
        User selectOne = userMapper.selectOne(wrapper);
        if(selectOne==null){
            log.warn("邮箱不存在: {}", email);
            // 注意：错误信息不要过于详细，防止用户名枚举攻击
            throw new UsernameNotFoundException("邮箱或密码错误");
        }

        // 检查账号是否被禁用（status = 1 表示禁用）
        if (Integer.valueOf(1).equals(selectOne.getStatus())) {
            throw new CustomException(ResultCode.USER_DISABLED);
        }
        //封装用户的权限
        List<GrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(selectOne.getRole()+""));

        // 使用构造函数注入，LoginUser 内部会对 null authorities 做防御处理
        return new LoginUser(selectOne, authorities);
    }
}
