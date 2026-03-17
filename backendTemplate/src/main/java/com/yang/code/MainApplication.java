package com.yang.code;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 应用程序启动入口
 * <p>
 * {@code @SpringBootApplication} 包含以下三个注解的功能：
 * - {@code @SpringBootConfiguration}：标记为配置类
 * - {@code @EnableAutoConfiguration}：启用自动配置
 * - {@code @ComponentScan}：扫描当前包及子包中的所有组件
 * </p>
 *
 * @author yang
 */
@SpringBootApplication
// 指定 Mapper 接口所在的包路径，驱动 MyBatis-Plus 自动生成代理实现
@MapperScan("com.yang.code.mapper")
@EnableScheduling
public class MainApplication {

    public static void main(String[] args) {
        SpringApplication.run(MainApplication.class, args);
    }
}
