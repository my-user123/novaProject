package com.yang.code.common.annotation;

import java.lang.annotation.*;

/**
 * 防止接口重复提交注解
 * <p>
 * 使用示例：
 * 
 * <pre>
 *   // 默认 3 秒内不允许重复提交
 *   {@code @RepeatSubmit}
 *   public Result<?> createOrder(@RequestBody OrderDTO dto) { ... }
 *
 *   // 自定义间隔时间（单位：毫秒）
 *   {@code @RepeatSubmit(interval = 5000, message = "请勿频繁下单")}
 *   public Result<?> placeOrder(@RequestBody OrderDTO dto) { ... }
 * </pre>
 * 
 * 配合 AOP 切面 + Redis 实现，以请求用户 ID + 接口方法作为唯一键进行幂等控制。
 * </p>
 *
 * @author yang
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RepeatSubmit {

    /**
     * 两次请求之间的最小间隔时间，单位：毫秒，默认 3000ms
     */
    int interval() default 3000;

    /**
     * 重复提交时返回的提示信息
     */
    String message() default "请勿重复提交，请稍后再试";
}
