package com.yang.code.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;


/**
 * 自定义线程池
 */
@Configuration
@EnableAsync  // 开启@Async支持
public class ThreadPoolConfig {
    @Bean("asyncPool")  // Bean名字，注入时用
    public Executor asyncPool() {
        return new ThreadPoolExecutor(
                10,                                   // 核心线程数
                50,                                   // 最大线程数
                60L, TimeUnit.SECONDS,                // 空闲线程存活时间
                new LinkedBlockingQueue<>(200),       // 队列容量
                new ThreadPoolExecutor.CallerRunsPolicy() // 队列满了，由调用者线程执行
        );
    }
}
