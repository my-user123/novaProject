package com.yang.code.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 登录响应 VO
 *
 * @author yang
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class LoginVO {

    /** JWT Token */
    private String token;

    /** Token 过期时间戳（毫秒） */
    private Long expiresAt;

    /** 用户 ID */
    private Long userId;

    /** 用户名 */
    private String username;

    /** 头像 URL */
    private String avatar;

    /** 邮箱 */
    private String email;

    /** 角色 */
    private Integer role;
}
