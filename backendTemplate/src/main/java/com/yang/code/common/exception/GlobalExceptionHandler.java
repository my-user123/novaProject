package com.yang.code.common.exception;

import com.yang.code.common.result.Result;
import com.yang.code.common.result.ResultCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 * <p>
 * 使用 {@code @RestControllerAdvice} 拦截所有 Controller 层抛出的异常，
 * 统一转换为标准 {@link Result} 格式返回给前端，避免直接暴露堆栈信息。
 * <br/>
 * 处理优先级（从高到低）：
 * 1. 参数校验异常（{@link MethodArgumentNotValidException}）
 * 2. 自定义业务异常（{@link CustomException}）
 * 3. Spring Security 权限异常（{@link AccessDeniedException}）
 * 4. 兜底异常（{@link Exception}）
 * </p>
 *
 * @author yang
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理参数校验失败异常（@Valid / @Validated 触发）
     * 提取第一个字段的校验错误信息返回，便于前端提示
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Result<Void> handleValidationException(MethodArgumentNotValidException ex) {
        BindingResult bindingResult = ex.getBindingResult();
        // 获取第一个字段的错误信息（通常只需提示一条）
        FieldError fieldError = bindingResult.getFieldError();
        String errorMessage = fieldError != null ? fieldError.getDefaultMessage() : "参数校验失败";
        log.warn("参数校验失败: {}", errorMessage);
        return Result.fail(ResultCode.BAD_REQUEST.getCode(), errorMessage);
    }

    /**
     * 处理自定义业务异常
     * Service 层通过 throw new CustomException(...) 主动触发
     */
    @ExceptionHandler(CustomException.class)
    public Result<Void> handleCustomException(CustomException ex) {
        // 业务异常不打印堆栈，只记录警告日志
        log.warn("业务异常: code={}, message={}", ex.getCode(), ex.getMessage());
        return Result.fail(ex.getCode(), ex.getMessage());
    }

    /**
     * 处理 Spring Security 权限不足异常
     * 当用户访问无权限的资源时触发（补充 SecurityConfig 中 handler 的处理）
     */
    @ExceptionHandler(AccessDeniedException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Result<Void> handleAccessDeniedException(AccessDeniedException ex) {
        log.warn("权限不足: {}", ex.getMessage());
        return Result.fail(ResultCode.FORBIDDEN);
    }

    /**
     * 兜底：处理所有未被明确捕获的异常
     * 避免将系统内部错误信息（如 NullPointerException）暴露给前端
     */
    @ExceptionHandler(Exception.class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    public Result<Void> handleException(Exception ex) {
        // 系统级异常需要打印完整堆栈以便排查
        log.error("系统内部异常: ", ex);
        return Result.fail(ResultCode.INTERNAL_SERVER_ERROR);
    }
}
