package com.yang.code.security.service;

import com.yang.code.domain.entity.User;
import lombok.Getter;
import lombok.ToString;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.List;

/**
 * Spring Security 登录用户封装类
 *
 * @author yang
 */

@ToString
@Getter
public class LoginUser implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 数据库用户实体 */
    private final User user;

    /**
     * 用户权限集合，不能返回 null，为空时返回 List.of()
     */
    private final List<GrantedAuthority> authorities;

    public LoginUser(User user, List<GrantedAuthority> authorities) {
        this.user = user;
        this.authorities = authorities != null ? authorities : List.of();
    }

    /** 获取用户 ID（代理到 User） */
    public Long getUserId() {
        return user.getId();
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }


    /**
     * 这里返回的密码 就是我们从数据库中查出来的用户的数据库中的密码 通常是已经加密的
     * 配置类里面写的密码编码器 主要是对前端传递过来的用户在网页上输入的密码进行编码的
     * @return 数据库中用户的密码
     */
    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getUsername();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    /** 账号是否启用（status=0 为正常） */
    @Override
    public boolean isEnabled() {
        return user.getStatus() == null || user.getStatus() == 0;
    }
}
