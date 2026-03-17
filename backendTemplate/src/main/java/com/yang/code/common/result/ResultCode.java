package com.yang.code.common.result;

import lombok.Getter;

/**
 * 统一响应状态码枚举
 * <p>
 * 与前端约定的响应码规范：
 * - 200xx：成功
 * - 400xx：客户端错误（参数校验、业务逻辑等）
 * - 401xx：认证/授权相关
 * - 500xx：服务器内部错误
 * </p>
 *
 * @author yang
 */
@Getter
public enum ResultCode {

    // ==================== 成功 ====================
    SUCCESS(200, "操作成功"),

    // ==================== 客户端错误 ====================
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或 Token 已过期，请重新登录"),
    FORBIDDEN(403, "权限不足，访问被拒绝"),
    NOT_FOUND(404, "请求的资源不存在"),
    METHOD_NOT_ALLOWED(405, "不支持该请求方法"),
    TOO_MANY_REQUESTS(429, "请求过于频繁，请稍后再试"),

    // ==================== 业务错误（4xxxx 段，可自行扩展） ====================
    // TODO 1: 在此添加业务相关的错误状态码，建议格式：模块代码 + 序号，例如 10001 = 用户模块
    USER_NOT_FOUND(10001, "用户不存在"),
    USER_DISABLED(10002, "账号已被禁用"),
    USERNAME_OR_PASSWORD_ERROR(10003, "用户名或密码错误"),
    USER_ALREADY_EXISTS(10004, "用户名已存在"),
    REPEAT_SUBMIT(10005, "请勿重复提交"),
    ALREADY_LIKED(10006, "您已经点赞过了"),
    ARTICLE_NOT_FOUND(10007, "文章不存在或已删除"),

    // ==================== 服务器错误 ====================
    INTERNAL_SERVER_ERROR(500, "服务器内部错误，请联系管理员"),
    SERVICE_UNAVAILABLE(503, "服务暂时不可用");

    /**
     * 响应状态码
     */
    private final int code;

    /**
     * 响应消息
     */
    private final String message;

    ResultCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
