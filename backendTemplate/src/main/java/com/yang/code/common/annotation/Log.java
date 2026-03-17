package com.yang.code.common.annotation;

import java.lang.annotation.*;

/**
 * 自定义操作日志注解
 * <p>
 * 使用示例：
 * 
 * <pre>
 *   {@code @Log(module = "用户管理", operation = "新增用户")}
 *   public Result<?> addUser(@RequestBody UserDTO dto) { ... }
 * </pre>
 * 
 * 配合 AOP 切面使用，记录接口调用信息（操作人、时间、参数、结果等）。
 * </p>
 *
 * @author yang
 */
// 注解可用于方法上
@Target(ElementType.METHOD)
// 注解在运行时可通过反射获取
@Retention(RetentionPolicy.RUNTIME)
// 生成 JavaDoc 时包含此注解
@Documented
public @interface Log {

    /**
     * 所属业务模块名称，例如"用户管理"
     */
    String module() default "";

    /**
     * 具体操作描述，例如"新增"、"删除"、"导出"
     */
    String operation() default "";

    /**
     * 是否记录请求参数（包含敏感信息的接口可设为 false）
     */
    boolean saveRequestData() default true;

    /**
     * 是否记录响应结果
     */
    boolean saveResponseData() default false;
}
