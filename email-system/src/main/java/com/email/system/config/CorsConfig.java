package com.email.system.config; // 包名必须和你的项目一致！

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * 跨域配置类：允许前端localhost:5173访问后端接口
 */
@Configuration // 告诉Spring这是一个配置类，启动时会加载
public class CorsConfig {

    // 定义跨域过滤器Bean，Spring会自动生效
    @Bean
    public CorsFilter corsFilter() {
        // 1. 创建跨域配置对象
        CorsConfiguration config = new CorsConfiguration();

        // 核心配置：允许前端地址跨域（必须和前端端口一致）
        config.addAllowedOriginPattern("*");

        // 允许前端携带Cookie（后续登录态保持需要）
        config.setAllowCredentials(true);

        // 允许所有请求方法（GET/POST/PUT/DELETE等）
        config.addAllowedMethod("*");

        // 允许所有请求头（如Content-Type、Token等）
        config.addAllowedHeader("*");

        // 2. 创建路径匹配器，指定哪些接口生效
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        // "/**" 表示所有后端接口都允许跨域
        source.registerCorsConfiguration("/**", config);

        // 3. 返回跨域过滤器
        return new CorsFilter(source);
    }
}