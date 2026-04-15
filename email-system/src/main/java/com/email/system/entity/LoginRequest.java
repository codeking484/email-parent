package com.email.system.entity;

import lombok.Data;

/**
 * 登录/注册请求参数实体类
 */
@Data
public class LoginRequest {
    // 用户名
    private String username;
    // 密码
    private String password;
}