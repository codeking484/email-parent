package com.email.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.email.system.entity.EmailInfo;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

import jakarta.mail.internet.MimeMessage;

import java.util.Map;


/** 邮件信息Service接口 */
public interface EmailInfoService extends IService<EmailInfo> {
    /** 分页查询邮件列表 */
    Page<EmailInfo> getEmailList(Integer pageNum, Integer pageSize);
    String generateSmartReply(EmailInfo mail);
    void sendEmailAsync(JavaMailSenderImpl sender, SimpleMailMessage message, String userEmail);
    void sendMimeMessageAsync(JavaMailSenderImpl sender, MimeMessage message, String userEmail);
    /** IMAP异步同步邮件 */
    void syncEmails(Long userId, String userEmail, String emailAuthCode, String folder);
}
