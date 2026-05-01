package com.email.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.EmailContact;
import com.email.system.entity.EmailInfo;
import com.email.system.entity.SysUser;
import com.email.system.service.EmailContactService;
import com.email.system.service.EmailInfoService;
import com.email.system.service.SysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.activation.DataHandler;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.internet.MimeUtility;
import jakarta.mail.util.ByteArrayDataSource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/email/info")
@CrossOrigin(origins = "*")
public class EmailInfoController {

    @Autowired
    private EmailInfoService emailInfoService;

    @Autowired
    private SysUserService sysUserService;

    @Autowired
    private EmailContactService emailContactService;

    @Autowired
    private JavaMailSender mailSender;

    /**
     * 发送器缓存：避免每次发信都重新创建 JavaMailSender 和配置 Properties
     * key = 用户邮箱, value = 预配置好的发送器实例
     */
    private final ConcurrentHashMap<String, JavaMailSenderImpl> senderCache = new ConcurrentHashMap<>();

    /**
     * 1. 邮件列表隔离
     */
    @GetMapping("/list")
    public Map<String, Object> getEmailList(@RequestParam(defaultValue = "inbox") String folder,
                                            @RequestParam String currentUsername) {
        Map<String, Object> result = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                result.put("code", 401);
                result.put("msg", "识别用户失败");
                return result;
            }

            LambdaQueryWrapper<EmailInfo> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(EmailInfo::getUserId, user.getId());

            if ("trash".equals(folder)) {
                wrapper.eq(EmailInfo::getIsDelete, 1);
            } else {
                wrapper.and(w -> w.eq(EmailInfo::getIsDelete, 0).or().isNull(EmailInfo::getIsDelete));
                if ("star".equals(folder)) {
                    wrapper.eq(EmailInfo::getIsStar, 1);
                } else if ("sent".equals(folder)) {
                    wrapper.eq(EmailInfo::getType, 1);
                } else if ("inbox".equals(folder)) {
                    wrapper.eq(EmailInfo::getType, 0);
                } else if ("draft".equals(folder)) {
                    wrapper.eq(EmailInfo::getType, 2);
                }
            }

            wrapper.orderByDesc(EmailInfo::getSendTime);
            List<EmailInfo> list = emailInfoService.list(wrapper);

            // 标记通讯录联系人：收件箱取发件人，发件箱取收件人
            Set<String> contactEmails = emailContactService.list(
                    new LambdaQueryWrapper<EmailContact>().eq(EmailContact::getUserId, user.getId())
            ).stream().map(c -> c.getEmail().toLowerCase().trim()).collect(Collectors.toSet());
            for (EmailInfo email : list) {
                String target = "sent".equals(folder) ? email.getRecipient() : email.getSender();
                String extracted = extractEmail(target);
                email.setIsContact(extracted != null && contactEmails.contains(extracted.toLowerCase().trim()) ? 1 : 0);
            }

            result.put("code", 200);
            result.put("data", list);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "查询失败：" + e.getMessage());
        }
        return result;
    }

    /**
     * 2. 统计隔离
     */
    @GetMapping("/stats")
    public Map<String, Object> getStats(@RequestParam String currentUsername) {
        Map<String, Object> res = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                res.put("code", 401);
                return res;
            }

            LambdaQueryWrapper<EmailInfo> baseWrapper = new LambdaQueryWrapper<>();
            baseWrapper.eq(EmailInfo::getUserId, user.getId());
            baseWrapper.and(w -> w.eq(EmailInfo::getIsDelete, 0).or().isNull(EmailInfo::getIsDelete));

            res.put("code", 200);
            res.put("total", emailInfoService.count(baseWrapper));
            res.put("sent", emailInfoService.count(baseWrapper.clone().eq(EmailInfo::getType, 1)));
            res.put("unread", emailInfoService.count(baseWrapper.clone().eq(EmailInfo::getType, 0).eq(EmailInfo::getStatus, 0)));
            res.put("stars", emailInfoService.count(baseWrapper.clone().eq(EmailInfo::getIsStar, 1)));
        } catch (Exception e) {
            res.put("code", 500);
        }
        return res;
    }

    /**
     * 3. 发送功能 (163/QQ 强力兼容版 + 发送器缓存优化 + 附件支持)
     */
    @PostMapping("/send")
    public Map<String, Object> sendRealEmail(
            @RequestParam String recipient,
            @RequestParam String subject,
            @RequestParam String content,
            @RequestParam String currentUsername,
            @RequestParam(value = "files", required = false) List<MultipartFile> files) {
        Map<String, Object> result = new HashMap<>();
        SysUser user = null;
        try {
            user = sysUserService.getOne(new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null || user.getEmail() == null || user.getEmailAuthCode() == null) {
                result.put("code", 403);
                result.put("msg", "请先在注册时绑定正确的邮箱和授权码");
                return result;
            }

            JavaMailSenderImpl customSender = senderCache.get(user.getEmail());
            if (customSender == null) {
                String host = user.getEmail().toLowerCase().endsWith("@163.com") ? "smtp.163.com" : "smtp.qq.com";
                customSender = new JavaMailSenderImpl();
                customSender.setHost(host);
                customSender.setPort(465);
                customSender.setUsername(user.getEmail());
                customSender.setPassword(user.getEmailAuthCode());
                customSender.setDefaultEncoding("UTF-8");
                Properties props = customSender.getJavaMailProperties();
                props.put("mail.smtp.auth", "true");
                props.put("mail.smtp.ssl.enable", "true");
                props.put("mail.smtp.socketFactory.port", "465");
                props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
                props.put("mail.smtp.ssl.protocols", "TLSv1.2");
                props.put("mail.smtp.connectiontimeout", "5000");
                props.put("mail.smtp.timeout", "10000");
                props.put("mail.smtp.writetimeout", "10000");
                senderCache.put(user.getEmail(), customSender);
            }

            // 使用 Jakarta Mail 原生 API 构建 MIME 邮件（multipart/mixed 确保附件可靠投递）
            MimeMessage mimeMessage = customSender.createMimeMessage();
            mimeMessage.setFrom(new InternetAddress(user.getEmail()));
            mimeMessage.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipient));
            mimeMessage.setSubject(subject, "UTF-8");

            MimeMultipart multipart = new MimeMultipart("mixed");

            // 正文
            MimeBodyPart textPart = new MimeBodyPart();
            textPart.setText(content, "UTF-8");
            multipart.addBodyPart(textPart);

            // 附件列表
            List<String> attachNames = new ArrayList<>();
            if (files != null && !files.isEmpty()) {
                for (MultipartFile file : files) {
                    if (file != null && !file.isEmpty()) {
                        String fileName = file.getOriginalFilename();
                        if (fileName != null && !fileName.isEmpty()) {
                            fileName = new java.io.File(fileName).getName();
                            byte[] fileBytes = file.getBytes();
                            // 添加到 MIME 邮件
                            MimeBodyPart attachPart = new MimeBodyPart();
                            attachPart.setDataHandler(new DataHandler(
                                    new ByteArrayDataSource(fileBytes, file.getContentType())));
                            attachPart.setFileName(MimeUtility.encodeText(fileName));
                            multipart.addBodyPart(attachPart);
                            attachNames.add(fileName);
                        }
                    }
                }
            }

            mimeMessage.setContent(multipart);
            mimeMessage.saveChanges();

            // 保存记录（含附件元数据）
            EmailInfo emailInfo = new EmailInfo();
            emailInfo.setUserId(user.getId());
            emailInfo.setSender(user.getEmail());
            emailInfo.setRecipient(recipient);
            emailInfo.setSubject(subject);
            emailInfo.setContent(content);
            if (!attachNames.isEmpty()) {
                emailInfo.setReplyContent(String.join("||", attachNames));
            }
            emailInfo.setSendTime(LocalDateTime.now());
            emailInfo.setStatus(1);
            emailInfo.setType(1);
            emailInfo.setIsDelete(0);
            emailInfoService.save(emailInfo);

            // 异步发送
            emailInfoService.sendMimeMessageAsync(customSender, mimeMessage, user.getEmail());

            result.put("code", 200);
            result.put("msg", "发送成功");
        } catch (Exception e) {
            e.printStackTrace();
            if (user != null) senderCache.remove(user.getEmail());
            result.put("code", 500);
            result.put("msg", "发送失败: " + e.getMessage());
        }
        return result;
    }

    @PostMapping("/trash/{id}")
    public Map<String, Object> toggleTrash(@PathVariable Long id, @RequestParam(defaultValue = "1") Integer isDelete) {
        Map<String, Object> res = new HashMap<>();
        EmailInfo email = new EmailInfo();
        email.setId(id);
        email.setIsDelete(isDelete);
        boolean success = emailInfoService.updateById(email);
        res.put("code", success ? 200 : 500);
        res.put("msg", success ? "操作成功" : "操作失败");
        return res;
    }

    @DeleteMapping("/delete/{id}")
    public Map<String, Object> hardDelete(@PathVariable Long id) {
        Map<String, Object> res = new HashMap<>();
        boolean success = emailInfoService.removeById(id);
        res.put("code", success ? 200 : 500);
        res.put("msg", success ? "已彻底删除" : "删除失败");
        return res;
    }

    @GetMapping("/ai-reply/{id}")
    public Map<String, Object> getAiReply(@PathVariable Long id) {
        Map<String, Object> res = new HashMap<>();
        try {
            EmailInfo mail = emailInfoService.getById(id);
            if (mail == null) {
                res.put("code", 404);
                res.put("msg", "未找到指定邮件");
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

    /**
     * IMAP 同步邮件（收件箱/发件箱），@Async 异步执行，接口秒回
     */
    @PostMapping("/sync")
    public Map<String, Object> syncEmails(@RequestParam(defaultValue = "inbox") String folder,
                                          @RequestParam String currentUsername) {
        Map<String, Object> result = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null || user.getEmail() == null || user.getEmailAuthCode() == null) {
                result.put("code", 403);
                result.put("msg", "请先绑定邮箱和授权码");
                return result;
            }
            emailInfoService.syncEmails(user.getId(), user.getEmail(), user.getEmailAuthCode(), folder);
            result.put("code", 200);
            result.put("msg", "同步已启动，后台处理中...");
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "同步异常: " + e.getMessage());
        }
        return result;
    }

    /**
     * 获取邮件附件列表
     */
    @GetMapping("/attachments/{emailId}")
    public Map<String, Object> getAttachments(@PathVariable Long emailId, @RequestParam String currentUsername) {
        Map<String, Object> res = new HashMap<>();
        try {
            EmailInfo email = emailInfoService.getById(emailId);
            if (email == null || email.getReplyContent() == null || email.getReplyContent().isEmpty()) {
                res.put("code", 200);
                res.put("data", new java.util.ArrayList<>());
                return res;
            }
            String[] names = email.getReplyContent().split("\\|\\|");
            res.put("code", 200);
            res.put("data", java.util.Arrays.asList(names));
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "获取附件列表失败");
        }
        return res;
    }

    /**
     * 下载邮件附件
     */
    @GetMapping("/download/{emailId}/{fileName}")
    public void downloadAttachment(@PathVariable Long emailId, @PathVariable String fileName,
                                   @RequestParam String currentUsername,
                                   jakarta.servlet.http.HttpServletResponse response) throws Exception {
        EmailInfo email = emailInfoService.getById(emailId);
        if (email == null || email.getMessageId() == null) {
            response.sendError(404, "邮件不存在");
            return;
        }
        String msgIdSafe = email.getMessageId().replaceAll("[^a-zA-Z0-9@._-]", "_");
        String uploadBase = System.getProperty("user.home") + "/smartmail-data/uploads/emails/";
        java.io.File file = new java.io.File(uploadBase + msgIdSafe + "/" + fileName);
        if (!file.exists()) {
            response.sendError(404, "附件不存在");
            return;
        }
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition", "attachment; filename=\"" +
                java.net.URLEncoder.encode(fileName, "UTF-8") + "\"");
        response.setContentLength((int) file.length());
        try (java.io.FileInputStream fis = new java.io.FileInputStream(file);
             java.io.OutputStream os = response.getOutputStream()) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = fis.read(buf)) > 0) os.write(buf, 0, len);
        }
    }

    /**
     * 保存草稿
     */
    @PostMapping("/draft")
    public Map<String, Object> saveDraft(@RequestBody EmailInfo emailInfo, @RequestParam String currentUsername) {
        Map<String, Object> result = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                result.put("code", 401);
                result.put("msg", "用户未登录");
                return result;
            }
            emailInfo.setUserId(user.getId());
            emailInfo.setType(2);
            emailInfo.setStatus(0);
            emailInfo.setIsDelete(0);
            emailInfo.setSendTime(LocalDateTime.now());
            if (emailInfo.getSender() == null || emailInfo.getSender().isEmpty()) {
                emailInfo.setSender(user.getEmail());
            }
            emailInfoService.save(emailInfo);
            result.put("code", 200);
            result.put("msg", "草稿已保存");
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "保存草稿失败: " + e.getMessage());
        }
        return result;
    }

    /**
     * 发送草稿：将草稿转为正式邮件并发送
     */
    @PostMapping("/send-draft/{id}")
    public Map<String, Object> sendDraft(@PathVariable Long id, @RequestParam String currentUsername) {
        Map<String, Object> result = new HashMap<>();
        SysUser user = null;
        try {
            user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null || user.getEmail() == null || user.getEmailAuthCode() == null) {
                result.put("code", 403);
                result.put("msg", "请先绑定邮箱和授权码");
                return result;
            }

            EmailInfo draft = emailInfoService.getById(id);
            if (draft == null || draft.getType() != 2) {
                result.put("code", 404);
                result.put("msg", "草稿不存在");
                return result;
            }

            // 获取或创建发送器
            JavaMailSenderImpl customSender = senderCache.get(user.getEmail());
            if (customSender == null) {
                String host = user.getEmail().toLowerCase().endsWith("@163.com") ? "smtp.163.com" : "smtp.qq.com";
                customSender = new JavaMailSenderImpl();
                customSender.setHost(host);
                customSender.setPort(465);
                customSender.setUsername(user.getEmail());
                customSender.setPassword(user.getEmailAuthCode());
                customSender.setDefaultEncoding("UTF-8");
                Properties props = customSender.getJavaMailProperties();
                props.put("mail.smtp.auth", "true");
                props.put("mail.smtp.ssl.enable", "true");
                props.put("mail.smtp.socketFactory.port", "465");
                props.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
                props.put("mail.smtp.ssl.protocols", "TLSv1.2");
                props.put("mail.smtp.connectiontimeout", "5000");
                props.put("mail.smtp.timeout", "10000");
                props.put("mail.smtp.writetimeout", "10000");
                senderCache.put(user.getEmail(), customSender);
            }

            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(user.getEmail());
            message.setTo(draft.getRecipient());
            message.setSubject(draft.getSubject());
            message.setText(draft.getContent());

            // 将草稿转为正式发送邮件
            draft.setType(1);
            draft.setSender(user.getEmail());
            draft.setSendTime(LocalDateTime.now());
            draft.setStatus(1);
            emailInfoService.updateById(draft);

            emailInfoService.sendEmailAsync(customSender, message, user.getEmail());

            result.put("code", 200);
            result.put("msg", "草稿已发送");
        } catch (Exception e) {
            if (user != null) senderCache.remove(user.getEmail());
            result.put("code", 500);
            result.put("msg", "发送草稿失败: " + e.getMessage());
        }
        return result;
    }

    private static final Pattern EMAIL_PATTERN = Pattern.compile("<([^>]+@[^>]+)>");

    /**
     * 从 "姓名 <email@domain>" 格式中提取纯邮箱地址，若已是纯邮箱则直接返回
     */
    private String extractEmail(String address) {
        if (address == null || address.isEmpty()) return null;
        Matcher m = EMAIL_PATTERN.matcher(address);
        if (m.find()) return m.group(1);
        if (address.contains("@")) return address.trim();
        return null;
    }
}