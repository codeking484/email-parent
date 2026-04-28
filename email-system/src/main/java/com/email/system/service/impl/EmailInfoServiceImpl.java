package com.email.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.email.system.entity.EmailInfo;
import com.email.system.mapper.EmailInfoMapper;
import com.email.system.service.EmailInfoService;
import com.email.system.utils.AiEngineUtils;
import com.email.system.utils.VectorStoreUtils;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeUtility;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/**
 * SmartMail 邮件信息Service实现类 - 高级智能回复引擎版本 (含 RAG 增强)
 */
@Service
public class EmailInfoServiceImpl extends ServiceImpl<EmailInfoMapper, EmailInfo> implements EmailInfoService {

    @Autowired
    private AiEngineUtils aiEngineUtils;

    // 【新增】：注入 RAG 向量知识库工具
    @Autowired
    private VectorStoreUtils vectorStoreUtils;

    @Override
    public Page<EmailInfo> getEmailList(Integer pageNum, Integer pageSize) {
        Page<EmailInfo> page = new Page<>(pageNum, pageSize);
        return this.page(page);
    }

    @Override
    public String generateSmartReply(EmailInfo mail) {
        if (mail == null) return "暂无邮件内容可供解析";

        String sender = (mail.getSender() != null) ? mail.getSender() : "未知发件人";
        String subject = (mail.getSubject() != null) ? mail.getSubject() : "无主题";
        String content = (mail.getContent() != null) ? mail.getContent().replaceAll("\\s+", " ").trim() : "无正文内容";

        // RAG 向量检索：Top-3 + 单条截断2000字符防prompt膨胀
        String ragContext = "";
        try {
            String query = content.length() > 400 ? content.substring(0, 400) : content;
            List<EmbeddingMatch<TextSegment>> matches = vectorStoreUtils.searchSimilar(query, 3);
            if (matches != null && !matches.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (EmbeddingMatch<TextSegment> m : matches) {
                    String text = m.embedded().text();
                    if (text.length() > 2000) text = text.substring(0, 2000);
                    sb.append(text).append("\n");
                }
                ragContext = sb.toString();
            }
        } catch (Exception e) {
            System.err.println("RAG检索异常: " + e.getMessage());
        }

        // 精简Prompt：保留全部业务规则 + 兜底机制
        String prompt = String.format(
            "企业行政助理拟稿。\n发件:%s\n主题:%s\n正文:%s\n%s" +
            "【铁律】\n" +
            "1.查询类(颜色/面料/尺码等):知识库有则全量列出,用顿号连接成段,用中文名不用代码,禁止省略禁止换行列表\n" +
            "2.通知类:确认收到并跟进\n3.邀约类:感谢并参加\n4.日常类:专业回复\n" +
            "【兜底】若提问意图不明、知识库无匹配信息或超出知识库范围，严禁编造，直接回复:" +
            "'您好：\\n\\n感谢您的来信！您的问题已收悉，我们会尽快核实相关信息并给您确切答复。如有其他问题，欢迎随时联系。\\n\\n期待您的回复！\\n管理员'\n" +
            "【禁忌】禁说'好的/为您全量输出/根据检索'等AI用语\n" +
            "【格式】您好：\\n(正文)\\n期待您的回复！\\n管理员",
            sender, subject,
            content.length() > 600 ? content.substring(0, 600) : content,
            ragContext.isEmpty() ? "" : "【知识库(唯一依据禁编造)】:\n" + ragContext
        );

        System.out.println("===== AI Prompt =====");
        System.out.println(prompt);

        try {
            String aiResult = aiEngineUtils.callAi(prompt);
            if (aiResult != null) {
                aiResult = aiResult.trim();
                if (!aiResult.isEmpty()) return aiResult;
            }
            System.err.println("AI返回空内容，降级处理");
        } catch (Exception e) {
            System.err.println("AI生成异常: " + e.getMessage());
        }
        return "您的邮件已收悉。我会尽快详细阅读并给您正式反馈。祝工作顺利！";
    }

    // ==================== 异步发信 ====================

    /**
     * 异步发送邮件：将耗时的SMTP网络握手和发送放到后台线程池执行
     */
    @Async
    public void sendEmailAsync(JavaMailSenderImpl sender, SimpleMailMessage message, String userEmail) {
        try {
            sender.send(message);
        } catch (Exception e) {
            System.err.println("异步发送失败 [" + userEmail + "]: " + e.getMessage());
        }
    }

    /**
     * 异步发送MIME邮件（支持附件）
     */
    @Async
    public void sendMimeMessageAsync(JavaMailSenderImpl sender, MimeMessage message, String userEmail) {
        try {
            sender.send(message);
        } catch (Exception e) {
            System.err.println("异步MIME发送失败 [" + userEmail + "]: " + e.getMessage());
        }
    }

    // ==================== IMAP 覆盖式同步邮件功能 ====================

    /**
     * 覆盖式 IMAP 邮件同步：拉取最新30封 → 不清洗不过滤 → 覆盖入库
     */
    @Async
    @Override
    public void syncEmails(Long userId, String userEmail, String emailAuthCode, String folder) {
        Store store = null;
        Folder mailFolder = null;
        try {
            String imapHost;
            String emailLower = userEmail.toLowerCase();
            if (emailLower.endsWith("@163.com") || emailLower.endsWith("@126.com")) {
                imapHost = "imap.163.com";
            } else if (emailLower.endsWith("@qq.com") || emailLower.endsWith("@foxmail.com")) {
                imapHost = "imap.qq.com";
            } else {
                System.err.println("同步失败：不支持该邮箱后缀 " + userEmail);
                return;
            }

            Properties props = new Properties();
            props.put("mail.imap.ssl.enable", "true");
            props.put("mail.imap.connectiontimeout", "8000");
            props.put("mail.imap.timeout", "12000");
            Session session = Session.getInstance(props, null);

            store = session.getStore("imaps");
            store.connect(imapHost, 993, userEmail, emailAuthCode);

            String folderName;
            if ("inbox".equals(folder)) {
                folderName = "INBOX";
            } else if ("sent".equals(folder)) {
                String sentFolder = null;
                for (String tryName : new String[]{"Sent Messages", "已发送", "Sent", "INBOX.Sent", "Sent Items"}) {
                    Folder f = store.getFolder(tryName);
                    if (f.exists()) { sentFolder = tryName; break; }
                }
                if (sentFolder == null) {
                    System.err.println("同步失败：未找到发件箱文件夹");
                    store.close();
                    return;
                }
                folderName = sentFolder;
            } else {
                System.err.println("同步失败：不支持的文件夹类型 " + folder);
                store.close();
                return;
            }

            mailFolder = store.getFolder(folderName);
            mailFolder.open(Folder.READ_ONLY);

            int count = mailFolder.getMessageCount();
            if (count == 0) {
                System.out.println("同步跳过：文件夹 " + folderName + " 为空");
                return;
            }

            int fetchLimit = 30;
            int start = Math.max(1, count - fetchLimit + 1);
            Message[] messages = mailFolder.getMessages(start, count);

            FetchProfile fp = new FetchProfile();
            fp.add(FetchProfile.Item.ENVELOPE);
            fp.add(FetchProfile.Item.FLAGS);
            mailFolder.fetch(messages, fp);

            int type = "inbox".equals(folder) ? 0 : 1;
            List<EmailInfo> toSave = new ArrayList<>();

            for (Message msg : messages) {
                try {
                    EmailInfo emailInfo = new EmailInfo();
                    emailInfo.setUserId(userId);
                    emailInfo.setMessageId(getHeader(msg, "Message-ID"));
                    emailInfo.setSender(getAddress(msg.getFrom()));
                    emailInfo.setRecipient(getAddress(msg.getAllRecipients()));
                    emailInfo.setSubject(msg.getSubject());
                    emailInfo.setContent(getSimpleContent(msg));
                    emailInfo.setSendTime(getMailDate(msg));
                    emailInfo.setType(type);
                    emailInfo.setStatus(0);
                    emailInfo.setIsStar(0);
                    emailInfo.setIsDelete(0);
                    toSave.add(emailInfo);
                } catch (Exception ignored) {}
            }

            LambdaQueryWrapper<EmailInfo> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.eq(EmailInfo::getUserId, userId)
                       .eq(EmailInfo::getType, type)
                       .ne(EmailInfo::getIsStar, 1);
            this.remove(delWrapper);
            if (!toSave.isEmpty()) {
                this.saveBatch(toSave);
            }

            System.out.println("异步同步完成 [" + folderName + "]：入库 " + toSave.size() + " 封");

        } catch (AuthenticationFailedException e) {
            System.err.println("同步失败：邮箱授权码验证失败");
        } catch (Exception e) {
            System.err.println("同步异常: " + e.getMessage());
        } finally {
            try { if (mailFolder != null) mailFolder.close(false); } catch (Exception ignored) {}
            try { if (store != null) store.close(); } catch (Exception ignored) {}
        }
    }

    private String getSimpleContent(Message msg) {
        try {
            return getText(msg);
        } catch (Exception e) {
            return "";
        }
    }

    private LocalDateTime getMailDate(Message msg) {
        try {
            java.util.Date d = msg.getSentDate();
            if (d != null) return LocalDateTime.ofInstant(d.toInstant(), ZoneId.systemDefault());
        } catch (Exception ignored) {}
        return LocalDateTime.now();
    }

    /**
     * 获取邮件头字段
     */
    private String getHeader(Message msg, String name) {
        try {
            String[] values = msg.getHeader(name);
            return (values != null && values.length > 0) ? values[0].trim() : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 解析地址数组，提取发件人名称与邮箱（解码MIME编码防止中文乱码）
     */
    private String getAddress(Address[] addresses) {
        if (addresses == null || addresses.length == 0) return "未知";
        Address addr = addresses[0];
        if (addr instanceof InternetAddress) {
            InternetAddress iAddr = (InternetAddress) addr;
            String email = iAddr.getAddress();
            String personal = iAddr.getPersonal();
            if (personal != null && !personal.isEmpty()) {
                try {
                    personal = MimeUtility.decodeText(personal);
                } catch (Exception ignored) {
                }
                return personal + " <" + email + ">";
            }
            return (email != null) ? email : addr.toString();
        }
        return addr.toString();
    }

    /**
     * 轻量提取邮件正文（不处理附件，同步专用）
     */
    private String getText(Part part) throws Exception {
        if (part.isMimeType("text/plain")) {
            String text = part.getContent().toString();
            return text.length() > 5000 ? text.substring(0, 5000) + "..." : text;
        }
        if (part.isMimeType("text/html")) {
            String text = Jsoup.clean(part.getContent().toString(), Safelist.basic());
            return text.length() > 5000 ? text.substring(0, 5000) + "..." : text;
        }
        if (part.isMimeType("multipart/*")) {
            try {
                Multipart multipart = (Multipart) part.getContent();
                for (int i = 0; i < multipart.getCount(); i++) {
                    String text = getText(multipart.getBodyPart(i));
                    if (!text.isEmpty()) return text;
                }
            } catch (Exception ignored) {}
        }
        return "";
    }

    /**
     * 提取邮件正文+附件（递归解析嵌套 MIME 结构，附件落盘到 attachments/{msgIdSafe}/ 目录）
     */
    private AttachmentResult getTextAndAttachments(Message message, String msgIdSafe) throws Exception {
        ParseResult result = parsePartRecursive(message, msgIdSafe);

        String text = result.text;
        if (result.isHtml && !text.isEmpty()) {
            text = Jsoup.clean(text, Safelist.basic());
        }
        if (text.length() > 10000) {
            text = text.substring(0, 10000) + "\n...(内容过长已截断)";
        }
        return new AttachmentResult(text, result.attachmentNames);
    }

    /**
     * 递归解析 MIME Part：处理嵌套的 multipart/mixed, multipart/alternative 等结构
     */
    private ParseResult parsePartRecursive(Part part, String msgIdSafe) throws Exception {
        String text = "";
        boolean isHtml = false;
        List<String> attachNames = new ArrayList<>();

        String disp = part.getDisposition();

        // 附件 / 内联资源处理：保存到磁盘并记录文件名
        if (Part.ATTACHMENT.equalsIgnoreCase(disp) || Part.INLINE.equalsIgnoreCase(disp)) {
            String fileName = part.getFileName();
            if (fileName != null && !fileName.isEmpty()) {
                try { fileName = MimeUtility.decodeText(fileName); } catch (Exception ignored) {}
                saveAttachmentToDisk(part, msgIdSafe, fileName);
                // 仅 ATTACHMENT 加入列表（INLINE 通常是内嵌图片，不展示在附件列表）
                if (Part.ATTACHMENT.equalsIgnoreCase(disp)) {
                    attachNames.add(fileName);
                }
            }
            return new ParseResult(text, isHtml, attachNames);
        }

        // 递归处理 multipart/* （mixed / alternative / related 等）
        if (part.isMimeType("multipart/*")) {
            try {
                Multipart multipart = (Multipart) part.getContent();
                for (int i = 0; i < multipart.getCount(); i++) {
                    BodyPart bodyPart = multipart.getBodyPart(i);
                    ParseResult inner = parsePartRecursive(bodyPart, msgIdSafe);
                    // 优先取 HTML 正文，没有则取 plain
                    if (inner.isHtml && (text.isEmpty() || !isHtml)) {
                        text = inner.text;
                        isHtml = true;
                    } else if (text.isEmpty() && !inner.text.isEmpty()) {
                        text = inner.text;
                        isHtml = inner.isHtml;
                    }
                    attachNames.addAll(inner.attachmentNames);
                }
            } catch (Exception e) {
                System.err.println("解析 multipart 异常: " + e.getMessage());
            }
            return new ParseResult(text, isHtml, attachNames);
        }

        // 正文提取：HTML 优先
        if (part.isMimeType("text/html")) {
            try { text = part.getContent().toString(); isHtml = true; } catch (Exception ignored) {}
        } else if (part.isMimeType("text/plain")) {
            try { text = part.getContent().toString(); } catch (Exception ignored) {}
        }

        return new ParseResult(text, isHtml, attachNames);
    }

    private static final String UPLOAD_BASE = System.getProperty("user.home") + "/smartmail-data/uploads/emails/";

    /**
     * 将附件流式保存到磁盘
     */
    private void saveAttachmentToDisk(Part part, String msgIdSafe, String fileName) throws Exception {
        java.io.File dir = new java.io.File(UPLOAD_BASE + msgIdSafe);
        if (!dir.exists()) dir.mkdirs();
        java.io.File out = new java.io.File(dir, fileName);
        try (java.io.InputStream in = part.getInputStream();
             java.io.FileOutputStream fos = new java.io.FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int len;
            while ((len = in.read(buf)) > 0) fos.write(buf, 0, len);
        }
    }

    private static class ParseResult {
        final String text;
        final boolean isHtml;
        final List<String> attachmentNames;
        ParseResult(String text, boolean isHtml, List<String> names) {
            this.text = text; this.isHtml = isHtml; this.attachmentNames = names;
        }
    }

    private static class AttachmentResult {
        final String text;
        final List<String> attachmentNames;
        AttachmentResult(String text, List<String> names) { this.text = text; this.attachmentNames = names; }
    }
}