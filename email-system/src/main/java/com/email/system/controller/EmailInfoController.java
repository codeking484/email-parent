package com.email.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.EmailInfo;
import com.email.system.service.EmailInfoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/email/info")
@CrossOrigin(origins = "*")
public class EmailInfoController {

    @Autowired
    private EmailInfoService emailInfoService;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String fromEmail;


    @GetMapping("/list")
    public Map<String, Object> getEmailList(@RequestParam(defaultValue = "inbox") String folder) {
        Map<String, Object> result = new HashMap<>();
        try {
            LambdaQueryWrapper<EmailInfo> wrapper = new LambdaQueryWrapper<>();

            // 如果是回收站，只查 isDelete = 1 的
            if ("trash".equals(folder)) {
                wrapper.eq(EmailInfo::getIsDelete, 1);
            } else {
                // 其他文件夹，必须是未被删除的邮件 (isDelete = 0 或 null)
                wrapper.and(w -> w.eq(EmailInfo::getIsDelete, 0).or().isNull(EmailInfo::getIsDelete));

                // 【核心修复】：移除了 inbox 的 type 限制，完全退回你原始的逻辑
                if ("star".equals(folder)) {
                    wrapper.eq(EmailInfo::getIsStar, 1);
                } else if ("sent".equals(folder)) {
                    wrapper.eq(EmailInfo::getType, 1);
                }
                // 如果是 inbox，不加任何额外条件，展示所有非删除邮件！
            }

            wrapper.orderByDesc(EmailInfo::getSendTime);
            List<EmailInfo> list = emailInfoService.list(wrapper);
            result.put("code", 200);
            result.put("data", list);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "查询失败：" + e.getMessage());
        }
        return result;
    }

    /**
     * 移入回收站 (软删除) / 从回收站还原
     */
    @PostMapping("/trash/{id}")
    public Map<String, Object> toggleTrash(@PathVariable Long id, @RequestParam(defaultValue = "1") Integer isDelete) {
        Map<String, Object> res = new HashMap<>();
        EmailInfo email = new EmailInfo();
        email.setId(id);
        email.setIsDelete(isDelete); // 1-移入回收站，0-还原
        boolean success = emailInfoService.updateById(email);
        res.put("code", success ? 200 : 500);
        res.put("msg", success ? "操作成功" : "操作失败");
        return res;
    }

    /**
     * 彻底删除 (硬删除)
     */
    @DeleteMapping("/delete/{id}")
    public Map<String, Object> hardDelete(@PathVariable Long id) {
        Map<String, Object> res = new HashMap<>();
        boolean success = emailInfoService.removeById(id);
        res.put("code", success ? 200 : 500);
        res.put("msg", success ? "已彻底删除" : "删除失败");
        return res;
    }

    /**
     * 智能回复接口：基于邮件上下文生成回复草稿
     */
    @GetMapping("/ai-reply/{id}")
    public Map<String, Object> getAiReply(@PathVariable Long id) {
        Map<String, Object> res = new HashMap<>();
        try {
            EmailInfo mail = emailInfoService.getById(id);
            if (mail == null) {
                res.put("code", 404);
                res.put("msg", "未找到指定邮件，无法解析上下文");
                return res;
            }
            String suggestion = emailInfoService.generateSmartReply(mail);
            res.put("code", 200);
            res.put("data", suggestion);
            res.put("msg", "AI拟稿成功");
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "智能引擎异常: " + e.getMessage());
        }
        return res;
    }

    /**
     * 切换星标状态
     */
    @PostMapping("/star/{id}")
    public Map<String, Object> toggleStar(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        try {
            EmailInfo email = emailInfoService.getById(id);
            if (email != null) {
                int newState = (email.getIsStar() == null || email.getIsStar() == 0) ? 1 : 0;
                email.setIsStar(newState);
                emailInfoService.updateById(email);
                result.put("code", 200);
                result.put("isStar", newState);
                result.put("msg", newState == 1 ? "已标记星标" : "已取消星标");
            } else {
                result.put("code", 404);
                result.put("msg", "邮件不存在");
            }
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "操作异常");
        }
        return result;
    }

    /**
     * 统计接口 (过滤掉回收站的邮件)
     */
    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        Map<String, Object> res = new HashMap<>();
        try {
            // 统计时排除 isDelete = 1 的邮件
            LambdaQueryWrapper<EmailInfo> baseWrapper = new LambdaQueryWrapper<>();
            baseWrapper.and(w -> w.eq(EmailInfo::getIsDelete, 0).or().isNull(EmailInfo::getIsDelete));

            long total = emailInfoService.count(baseWrapper);
            long sent = emailInfoService.count(baseWrapper.clone().eq(EmailInfo::getType, 1));
            long unread = emailInfoService.count(baseWrapper.clone().eq(EmailInfo::getStatus, 0));
            long stars = emailInfoService.count(baseWrapper.clone().eq(EmailInfo::getIsStar, 1));

            res.put("code", 200);
            res.put("total", total);
            res.put("sent", sent);
            res.put("unread", unread);
            res.put("stars", stars);
        } catch (Exception e) {
            res.put("code", 500);
        }
        return res;
    }

    /**
     * 发送真实邮件
     */
    @PostMapping("/send")
    public Map<String, Object> sendRealEmail(@RequestBody EmailInfo emailInfo) {
        Map<String, Object> result = new HashMap<>();
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(fromEmail);
            message.setTo(emailInfo.getRecipient());
            message.setSubject(emailInfo.getSubject());
            message.setText(emailInfo.getContent());
            mailSender.send(message);

            emailInfo.setSender(fromEmail);
            emailInfo.setSendTime(LocalDateTime.now());
            emailInfo.setStatus(1);
            emailInfo.setType(1);
            emailInfo.setIsStar(0);
            emailInfo.setIsDelete(0); // 默认不进回收站
            emailInfoService.save(emailInfo);
            result.put("code", 200);
            result.put("msg", "发送成功");
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "系统异常：" + e.getMessage());
        }
        return result;
    }

    /**
     * 标记为已读
     */
    @PostMapping("/read/{id}")
    public Map<String, Object> markAsRead(@PathVariable Long id) {
        EmailInfo email = new EmailInfo();
        email.setId(id);
        email.setStatus(1);
        emailInfoService.updateById(email);
        Map<String, Object> res = new HashMap<>();
        res.put("code", 200);
        return res;
    }
}