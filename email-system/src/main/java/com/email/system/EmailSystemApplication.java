package com.email.system;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.email.system.mapper")
public class EmailSystemApplication {
    public static void main(String[] args) {
        SpringApplication.run(EmailSystemApplication.class, args);
        System.out.println("===== 后端服务启动成功 =====");
    }
}