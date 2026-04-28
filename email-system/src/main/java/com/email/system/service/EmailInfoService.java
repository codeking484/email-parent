package com.email.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.email.system.entity.EmailInfo;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import jakarta.mail.internet.MimeMessage;

import java.util.Map;


/**
 * 邮件信息Service接口
 */
public interface EmailInfoService extends IService<EmailInfo> {
    /**
     * 分页查询邮件列表
     * @param pageNum 页码
     * @param pageSize 页大小
     * @return 分页结果
     */
    Page<EmailInfo> getEmailList(Integer pageNum, Integer pageSize);
    String generateSmartReply(EmailInfo mail);
    void sendEmailAsync(JavaMailSenderImpl sender, SimpleMailMessage message, String userEmail);
    void sendMimeMessageAsync(JavaMailSenderImpl sender, MimeMessage message, String userEmail);
    /**
     * IMAP 同步邮件（收件箱/发件箱），同步阻塞等待完成，返回同步结果供前端展示
     * @param userId 用户ID
     * @param userEmail 用户邮箱
     * @param emailAuthCode 授权码
     * @param folder inbox 或 sent
     * @return 同步结果 (code, msg, total, newCount)
     */
    Map<String, Object> syncEmails(Long userId, String userEmail, String emailAuthCode, String folder);
}
