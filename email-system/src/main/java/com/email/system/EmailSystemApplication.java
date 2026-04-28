package com.email.system;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@MapperScan("com.email.system.mapper")
@EnableAsync
public class EmailSystemApplication {
    public static void main(String[] args) {
        SpringApplication.run(EmailSystemApplication.class, args);
        System.out.println("===== 后端服务启动成功 =====");
    }
}