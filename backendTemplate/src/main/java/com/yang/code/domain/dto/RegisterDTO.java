package com.yang.code.domain.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 用户注册请求参数
 *
 * @author yang
 */
@Data
public class RegisterDTO {

    /** 邮箱（同时作为登录账号） */
    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String email;

    /** 密码（至少 6 位） */
    @NotBlank(message = "密码不能为空")
    @Size(min = 6, message = "密码长度不能少于 6 位")
    private String password;

    /** 重复密码（前端做一致性校验；后端 Service 层二次确认） */
    @NotBlank(message = "确认密码不能为空")
    private String confirmPassword;

    /** 邮箱验证码 */
    @NotBlank(message = "邮箱验证码不能为空")
    private String code;
}
