package com.yang.code.common.result;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 全局统一响应包装类
 * <p>
 * 前后端通信协议，所有接口的响应体均使用此类封装。
 * 响应结构示例：
 * 
 * <pre>
 * {
 *   "code": 200,
 *   "message": "操作成功",
 *   "data": { ... }
 * }
 * </pre>
 * 
 * 快速使用示例：
 * 
 * <pre>
 * // 成功，携带数据
 * return Result.success(userVO);
 *
 * // 成功，无数据
 * return Result.success();
 *
 * // 失败，使用预定义错误码
 * return Result.fail(ResultCode.USER_NOT_FOUND);
 *
 * // 失败，自定义消息
 * return Result.fail("用户名不能为空");
 * </pre>
 * </p>
 *
 * @param <T> 响应数据的类型
 * @author yang
 */
@Data
// 序列化时忽略值为 null 的字段，保持响应体简洁
// @JsonInclude(JsonInclude.Include.NON_NULL)
public class Result<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 响应状态码
     */
    private int code;

    /**
     * 响应消息
     */
    private String message;

    /**
     * 响应数据（可为 null）
     */
    private T data;

    // ==================== 构造器（私有，强制通过静态工厂方法创建） ====================

    private Result() {
    }

    private Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    // ==================== 成功响应 ====================

    /**
     * 成功，无返回数据
     */
    public static <T> Result<T> success() {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), null);
    }

    /**
     * 成功，携带数据
     *
     * @param data 响应数据
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), ResultCode.SUCCESS.getMessage(), data);
    }

    /**
     * 成功，自定义消息 + 数据
     *
     * @param message 自定义提示消息
     * @param data    响应数据
     */
    public static <T> Result<T> success(String message, T data) {
        return new Result<>(ResultCode.SUCCESS.getCode(), message, data);
    }

    // ==================== 失败响应 ====================

    /**
     * 失败，使用预定义的 {@link ResultCode}
     *
     * @param resultCode 状态码枚举
     */
    public static <T> Result<T> fail(ResultCode resultCode) {
        return new Result<>(resultCode.getCode(), resultCode.getMessage(), null);
    }

    /**
     * 失败，自定义状态码和消息
     *
     * @param code    状态码
     * @param message 错误消息
     */
    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }

    /**
     * 失败，使用服务器内部错误码，自定义消息
     *
     * @param message 错误消息
     */
    public static <T> Result<T> fail(String message) {
        return new Result<>(ResultCode.INTERNAL_SERVER_ERROR.getCode(), message, null);
    }

    // ==================== 判断方法 ====================

    /**
     * 判断当前响应是否成功
     */
    public boolean isSuccess() {
        return this.code == ResultCode.SUCCESS.getCode();
    }
}
