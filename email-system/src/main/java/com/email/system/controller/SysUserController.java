package com.email.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.LoginRequest;
import com.email.system.entity.SysUser;
import com.email.system.service.SysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime; // 新增了时间包，用于注册时记录时间
import java.util.HashMap;
import java.util.Map;

/**
 * 用户控制器（登录、注册与账号设置接口）
 */
@RestController
@RequestMapping("/sys/user")
@CrossOrigin(origins = "*", maxAge = 3600) // 开放全域跨域，防止本地打开 HTML 报错
public class SysUserController {

    @Autowired
    private SysUserService sysUserService;

    /**
     * 登录接口
     */
    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest loginRequest) {
        Map<String, Object> result = new HashMap<>();

        // 1. 校验参数
        if (loginRequest.getUsername() == null || loginRequest.getPassword() == null) {
            result.put("code", 400);
            result.put("msg", "用户名或密码不能为空");
            return result;
        }

        // 2. 查询用户
        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, loginRequest.getUsername());
        SysUser sysUser = sysUserService.getOne(queryWrapper);

        // 3. 验证用户和密码
        if (sysUser == null) {
            result.put("code", 401);
            result.put("msg", "用户名不存在");
        } else if (!sysUser.getPassword().equals(loginRequest.getPassword())) {
            result.put("code", 401);
            result.put("msg", "密码错误");
        } else {
            result.put("code", 200);
            result.put("msg", "登录成功");
            result.put("data", sysUser);
        }

        return result;
    }

    /**
     * 注册新账号接口 (新增功能)
     */
    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody SysUser sysUser) {
        Map<String, Object> result = new HashMap<>();

        // 1. 基本参数校验
        if (sysUser.getUsername() == null || sysUser.getUsername().trim().isEmpty() ||
                sysUser.getPassword() == null || sysUser.getPassword().trim().isEmpty()) {
            result.put("code", 400);
            result.put("msg", "用户名或密码不能为空");
            return result;
        }

        // 2. 检查账号是否已被注册
        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, sysUser.getUsername());
        long count = sysUserService.count(queryWrapper);

        if (count > 0) {
            result.put("code", 409); // 409 冲突状态码
            result.put("msg", "该账号名称已被占用，请换一个试试");
            return result;
        }

        // 3. 执行注册逻辑 (初始化新用户)
        try {
            // 默认设置为普通用户权限 (0-普通用户, 1-管理员)
            sysUser.setRole(0);
            sysUser.setCreateTime(LocalDateTime.now());
            sysUser.setUpdateTime(LocalDateTime.now());

            // 存入数据库
            boolean success = sysUserService.save(sysUser);

            if (success) {
                result.put("code", 200);
                result.put("msg", "注册成功");
            } else {
                result.put("code", 500);
                result.put("msg", "数据库保存失败，请检查数据表结构");
            }
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "系统异常：" + e.getMessage());
        }

        return result;
    }

    /**
     * 修改密码接口
     */
    @PostMapping("/updatePwd")
    public Map<String, Object> updatePwd(@RequestBody Map<String, String> params) {
        Map<String, Object> result = new HashMap<>();

        // 获取前端传来的参数。如果前端没传用户名，我们默认修改 "admin" 的密码
        String username = params.getOrDefault("username", "admin");
        String oldPassword = params.get("oldPassword");
        String newPassword = params.get("newPassword");

        // 1. 校验参数是否为空
        if (oldPassword == null || newPassword == null || oldPassword.isEmpty() || newPassword.isEmpty()) {
            result.put("code", 400);
            result.put("msg", "原密码和新密码不能为空");
            return result;
        }

        // 2. 查出当前用户
        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, username);
        SysUser sysUser = sysUserService.getOne(queryWrapper);

        // 3. 核心校验与更新逻辑
        if (sysUser == null) {
            result.put("code", 404);
            result.put("msg", "找不到该账号信息");
        } else if (!sysUser.getPassword().equals(oldPassword)) {
            // 原密码不对，拒绝修改
            result.put("code", 401);
            result.put("msg", "原密码输入不正确，请重试");
        } else {
            // 验证通过，覆盖新密码
            sysUser.setPassword(newPassword);
            sysUserService.updateById(sysUser);

            result.put("code", 200);
            result.put("msg", "密码修改成功");
        }

        return result;
    }
}