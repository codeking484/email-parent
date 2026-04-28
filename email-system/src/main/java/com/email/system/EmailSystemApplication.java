package com.email.system;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

@SpringBootApplication
@MapperScan("com.email.system.mapper")
@EnableAsync
public class EmailSystemApplication {
    public static void main(String[] args) {
        SpringApplication.run(EmailSystemApplication.class, args);
        System.out.println("===== 后端服务启动成功 =====");
    }

    /**
     * 异步任务线程池：避免 SimpleAsyncTaskExecutor 无限创建线程，
     * 确保同步和发信任务不会因线程排队而阻塞
     */
    @Bean(name = "taskExecutor")
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("smartmail-async-");
        executor.setRejectedExecutionHandler(
                new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
}