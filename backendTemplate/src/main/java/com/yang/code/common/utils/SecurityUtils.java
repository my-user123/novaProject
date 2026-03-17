package com.yang.code.common.utils;

import com.yang.code.common.exception.CustomException;
import com.yang.code.common.result.ResultCode;
import com.yang.code.domain.entity.User;
import com.yang.code.security.service.LoginUser;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Spring Security 工具类
 * <p>
 * 提供从 SecurityContext 中快速获取当前登录用户信息的静态方法。
 * <br/>
 * 使用示例：
 *
 * <pre>
 * // 获取当前登录用户 ID
 * Long userId = SecurityUtils.getCurrentUserId();
 *
 * // 获取完整的登录用户对象（含权限信息）
 * LoginUser loginUser = SecurityUtils.getCurrentLoginUser();
 *
 * // 判断当前用户是否拥有某角色
 * boolean isAdmin = SecurityUtils.hasRole("ROLE_ADMIN");
 * </pre>
 * </p>
 *
 * @author yang
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * 获取当前请求的认证信息
     *
     * @return Authentication 对象，未认证时返回 null
     */
    public static Authentication getAuthentication() {
        return SecurityContextHolder.getContext().getAuthentication();
    }

    /**
     * 获取当前登录的 {@link LoginUser} 对象
     * getAuthentication() 是去 SecurityContextHolder 里面获取
     *
     * @return 当前登录用户，未登录时抛出 {@link CustomException}
     */
    public static User getCurrentLoginUser() {
        Authentication authentication = getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new CustomException(ResultCode.UNAUTHORIZED);
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof User user) {
            return user;
        }
        throw new CustomException(ResultCode.UNAUTHORIZED);
    }

    /**
     * 获取当前登录用户 ID
     *
     * @return 用户 ID，未登录时抛出异常
     */
    public static Long getCurrentUserId() {
        return getCurrentLoginUser().getId();
    }

    /**
     * 获取当前登录用户名
     *
     * @return 用户名，未登录时抛出异常
     */
    public static String getCurrentUsername() {
        return getCurrentLoginUser().getUsername();
    }

    /**
     * 判断当前用户是否拥有指定角色
     *
     * @param role 角色标识，例如 "ROLE_ADMIN"
     * @return true 表示拥有该角色
     */
    public static boolean hasRole(String role) {
        Authentication authentication = getAuthentication();
        if (authentication == null) {
            return false;
        }
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(role));
    }

    /**
     * 判断当前用户是否已认证（已登录）
     * 注意：Spring Security 未登录时会注入 AnonymousAuthenticationToken，
     * 其 isAuthenticated() 也返回 true，因此必须额外检查 principal 类型。
     * 在任何的接口中 都可以安全的进行使用
     *
     * @return true 表示是真实登录用户（principal 为 User 对象）
     */
    public static boolean isAuthenticated() {
        Authentication authentication = getAuthentication();
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }


    /**
     * 不抛异常，未登录返回 null 也就是在白名单（登录或者不登陆都行的接口）的接口及对应的实现类里面
     * 我们使用这个
     */
    public static Long getCurrentUserIdSafely() {
        try {
            return getCurrentUserId();
        } catch (CustomException e) {
            return null;
        }
    }


}
