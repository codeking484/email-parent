package com.email.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.LoginRequest;
import com.email.system.entity.SysUser;
import com.email.system.service.SysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** 用户控制器 */
@RestController
@RequestMapping("/sys/user")
// 允许跨域并携带Cookie
@CrossOrigin(originPatterns = "*", allowCredentials = "true", maxAge = 3600)
public class SysUserController {

    @Autowired
    private SysUserService sysUserService;

    // 密码格式正则
    private static final String PWD_REGEX = "^(?=.*[0-9])(?=.*[a-zA-Z]).{6,16}$";

    /** 获取注册验证码 */
    @GetMapping("/getConsoleCaptcha")
    public Map<String, Object> getConsoleCaptcha(HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        // 生成4位随机验证码
        String code = String.valueOf(new Random().nextInt(8999) + 1000);

        // 存入Session供校验
        session.setAttribute("reg_captcha", code);

        // 在控制台打印验证码
        System.out.println("\n" + "=".repeat(40));
        System.out.println("   [注册验证码] 收到申请，验证码为: " + code);
        System.out.println("=".repeat(40) + "\n");

        result.put("code", 200);
        result.put("msg", "验证码已生成，请在 IDE 控制台查看");
        return result;
    }

    /** 用户登录 */
    @PostMapping("/login")
    public Map<String, Object> login(@RequestBody LoginRequest loginRequest, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, loginRequest.getUsername());
        SysUser sysUser = sysUserService.getOne(queryWrapper);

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

    /** 用户注册 */
    @PostMapping("/register")
    public Map<String, Object> register(@RequestBody SysUser sysUser, @RequestParam String captcha, HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        // 验证码校验
        String sessionCode = (String) session.getAttribute("reg_captcha");
        if (sessionCode == null || !sessionCode.equalsIgnoreCase(captcha)) {
            result.put("code", 400);
            result.put("msg", "验证码错误、已失效或未获取验证码");
            return result;
        }

        // 必填参数校验
        if (sysUser.getUsername() == null || sysUser.getPassword() == null ||
                sysUser.getEmail() == null || sysUser.getEmail().trim().isEmpty() ||
                sysUser.getEmailAuthCode() == null || sysUser.getEmailAuthCode().trim().isEmpty()) {
            result.put("code", 400);
            result.put("msg", "用户名、密码、绑定的邮箱及授权码均不能为空");
            return result;
        }

        // 密码格式校验
        if (!sysUser.getPassword().matches(PWD_REGEX)) {
            result.put("code", 400);
            result.put("msg", "密码格式不正确：须为6-16位，且包含字母和数字");
            return result;
        }

        // 用户名查重
        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, sysUser.getUsername());
        if (sysUserService.count(queryWrapper) > 0) {
            result.put("code", 409);
            result.put("msg", "该账号名称已被占用，请换一个试试");
            return result;
        }

        // 保存用户
        try {
            sysUser.setRole(0);
            sysUser.setCreateTime(LocalDateTime.now());
            sysUser.setUpdateTime(LocalDateTime.now());
            if (sysUserService.save(sysUser)) {
                session.removeAttribute("reg_captcha");
                result.put("code", 200);
                result.put("msg", "注册成功");
            } else {
                result.put("code", 500);
                result.put("msg", "数据库保存失败");
            }
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "系统异常：" + e.getMessage());
        }
        return result;
    }

    /** 修改密码 */
    @PostMapping("/updatePwd")
    public Map<String, Object> updatePwd(@RequestBody Map<String, String> params) {
        Map<String, Object> result = new HashMap<>();
        String username = params.getOrDefault("username", "admin");
        String oldPassword = params.get("oldPassword");
        String newPassword = params.get("newPassword");

        if (newPassword == null || !newPassword.matches(PWD_REGEX)) {
            result.put("code", 400);
            result.put("msg", "新密码须为6-16位，且包含字母和数字");
            return result;
        }

        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, username);
        SysUser sysUser = sysUserService.getOne(queryWrapper);

        if (sysUser == null || !sysUser.getPassword().equals(oldPassword)) {
            result.put("code", 401);
            result.put("msg", "账号不存在或原密码错误");
        } else {
            sysUser.setPassword(newPassword);
            sysUserService.updateById(sysUser);
            result.put("code", 200);
            result.put("msg", "密码修改成功");
        }
        return result;
    }

    /** 找回密码 */
    @PostMapping("/forgotPwd")
    public Map<String, Object> forgotPwd(@RequestBody Map<String, String> params,
                                         @RequestParam String captcha,
                                         HttpSession session) {
        Map<String, Object> result = new HashMap<>();

        // 验证码校验
        String sessionCode = (String) session.getAttribute("reg_captcha");
        if (sessionCode == null || !sessionCode.equalsIgnoreCase(captcha)) {
            result.put("code", 400);
            result.put("msg", "验证码错误、已失效或未获取验证码");
            return result;
        }

        String username = params.get("username");
        String email = params.get("email");
        String newPassword = params.get("newPassword");

        // 参数校验
        if (username == null || email == null || newPassword == null) {
            result.put("code", 400);
            result.put("msg", "账号、绑定邮箱和新密码均不能为空");
            return result;
        }

        // 密码格式校验
        if (!newPassword.matches(PWD_REGEX)) {
            result.put("code", 400);
            result.put("msg", "新密码格式不正确：须为6-16位，且包含字母和数字");
            return result;
        }

        // 查找用户
        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, username)
                    .eq(SysUser::getEmail, email);
        SysUser sysUser = sysUserService.getOne(queryWrapper);

        if (sysUser == null) {
            result.put("code", 404);
            result.put("msg", "账号不存在或绑定的邮箱不匹配");
            return result;
        }

        // 更新密码
        sysUser.setPassword(newPassword);
        sysUser.setUpdateTime(LocalDateTime.now());
        sysUserService.updateById(sysUser);
        session.removeAttribute("reg_captcha");

        result.put("code", 200);
        result.put("msg", "密码重置成功，请使用新密码登录");
        return result;
    }

    /** 获取账户信息 */
    @GetMapping("/getProfile")
    public Map<String, Object> getProfile(@RequestParam String username) {
        Map<String, Object> result = new HashMap<>();
        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, username);
        SysUser sysUser = sysUserService.getOne(queryWrapper);

        if (sysUser == null) {
            result.put("code", 404);
            result.put("msg", "用户不存在");
        } else {
            result.put("code", 200);
            Map<String, Object> data = new HashMap<>();
            data.put("email", sysUser.getEmail());
            data.put("emailAuthCode", sysUser.getEmailAuthCode());
            data.put("phone", sysUser.getPhone());
            data.put("signature", sysUser.getSignature());
            result.put("data", data);
        }
        return result;
    }

    /** 更新账户信息 */
    @PostMapping("/updateProfile")
    public Map<String, Object> updateProfile(@RequestBody Map<String, String> params) {
        Map<String, Object> result = new HashMap<>();
        String username = params.get("username");
        String email = params.get("email");
        String emailAuthCode = params.get("emailAuthCode");

        if (username == null || email == null || emailAuthCode == null) {
            result.put("code", 400);
            result.put("msg", "参数不完整");
            return result;
        }

        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, username);
        SysUser sysUser = sysUserService.getOne(queryWrapper);

        if (sysUser == null) {
            result.put("code", 404);
            result.put("msg", "用户不存在");
        } else {
            sysUser.setEmail(email);
            sysUser.setEmailAuthCode(emailAuthCode);
            if (params.get("phone") != null) sysUser.setPhone(params.get("phone"));
            if (params.get("signature") != null) sysUser.setSignature(params.get("signature"));
            sysUser.setUpdateTime(LocalDateTime.now());
            sysUserService.updateById(sysUser);
            result.put("code", 200);
            result.put("msg", "账户信息更新成功");
        }
        return result;
    }
}