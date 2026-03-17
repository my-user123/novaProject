package com.yang.code.common.exception;

import com.yang.code.common.result.ResultCode;
import lombok.Getter;

/**
 * 自定义业务异常
 * <p>
 * 用于在 Service 层主动抛出业务逻辑错误，由 {@link GlobalExceptionHandler} 统一捕获并封装响应。
 * <br/>
 * 使用示例：
 * 
 * <pre>
 * // 方式一：使用预定义错误码（推荐）
 * throw new CustomException(ResultCode.USER_NOT_FOUND);
 *
 * // 方式二：自定义消息
 * throw new CustomException("该商品库存不足");
 *
 * // 方式三：自定义状态码 + 消息
 * throw new CustomException(40001, "订单状态异常");
 * </pre>
 * </p>
 *
 * @author yang
 */
@Getter
public class CustomException extends RuntimeException {

    /**
     * 错误状态码
     */
    private final int code;

    /**
     * 错误消息
     */
    private final String message;

    /**
     * 使用预定义的 {@link ResultCode} 构造异常（推荐方式）
     */
    public CustomException(ResultCode resultCode) {
        super(resultCode.getMessage());
        this.code = resultCode.getCode();
        this.message = resultCode.getMessage();
    }

    /**
     * 自定义消息，状态码默认为 500
     */
    public CustomException(String message) {
        super(message);
        this.code = ResultCode.INTERNAL_SERVER_ERROR.getCode();
        this.message = message;
    }

    /**
     * 完全自定义状态码和消息
     */
    public CustomException(int code, String message) {
        super(message);
        this.code = code;
        this.message = message;
    }
}
