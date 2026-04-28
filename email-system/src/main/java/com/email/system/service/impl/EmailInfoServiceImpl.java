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

    /**
     * 核心功能：基于大语言模型（LLM）与 RAG 的上下文感知回复生成
     */
    @Override
    public String generateSmartReply(EmailInfo mail) {
        if (mail == null) return "暂无邮件内容可供解析";

        // 1. 结构化邮件上下文及数据清洗
        String sender = (mail.getSender() != null) ? mail.getSender() : "未知发件人";
        String subject = (mail.getSubject() != null) ? mail.getSubject() : "无主题";
        String content = (mail.getContent() != null) ? mail.getContent().replaceAll("\\s+", " ") : "无正文内容";

        // ==========================================
        // 2. 【核心新增：RAG 检索增强段落】
        // ==========================================
        StringBuilder referenceContext = new StringBuilder();
        try {
            List<EmbeddingMatch<TextSegment>> relevantMails = vectorStoreUtils.searchSimilar(content, 10);

            if (relevantMails != null && !relevantMails.isEmpty()) {
                for (int i = 0; i < relevantMails.size(); i++) {
                    referenceContext.append(i + 1).append(". ")
                            .append(relevantMails.get(i).embedded().text())
                            .append("\n");
                }
            } else {
                referenceContext.append("暂无相关系统档案，请基于常识判断或告知查无此信息。");
            }
        } catch (Exception e) {
            System.err.println("RAG 检索失败，退回基础生成模式: " + e.getMessage());
            referenceContext.append("暂无相关系统档案，请基于常识判断或告知查无此信息。");
        }

        System.out.println("================= 大模型即将阅读的知识库 =================");
        System.out.println(referenceContext.toString());
        System.out.println("========================================================");

        String prompt = String.format(
                "### Role\n你是一位极其严谨的专业企业行政助理与客户服务专家。\n\n" +
                        "### Context\n我们需要回复以下这封新收到的邮件。\n" +
                        "- 发件人: %s\n" +
                        "- 邮件主题: %s\n" +
                        "- 原始正文: %s\n\n" +
                        "### Knowledge Base (检索到的相关内部资料)\n" +
                        "【注意】：以下是系统提供的唯一事实依据。\n" +
                        "[%s]\n\n" +
                        "### 🔴 Rules (意图识别与最高执行铁律)\n" +
                        "在拟稿前，判断对方邮件的意图，并严格执行以下策略：\n" +
                        "1. 【业务与档案查询类】：对方询问商品档案信息（如颜色、面料、尺码等）。\n" +
                        "   - ⚠️ 反截断红线（生死指令）：当顾客询问有哪些选项时，不管知识库里有多少个，你必须将它们【一个不漏地全量输出】！绝不能使用等、以此类推进行省略。\n" +
                        "   - 💎 专业属性应用：现在的档案数据非常规范，包含标准的中文名称（如：藏青色、100%%纯棉）以及特性说明/参数。回复时，请【直接使用中文名称】，不要向外输出内部代码（如 BLK、COT）。若顾客询问特定需求（如透气、身高175穿什么），你必须聪明地结合档案中的特性说明和参数进行专业解答与推荐。\n" +
                        "   - 💡 强制排版策略：绝对禁止使用垂直的换行列表！列举大量选项（如颜色）时，必须把所有选项用【顿号（、）】连接起来，写成完整的一段话。\n" +
                        "2. 【接收通知类】：对方下发通知。\n" +
                        "   - 表达已收到并会跟进，严禁重复对方原文。\n" +
                        "3. 【邀约请求类】：对方发送会议邀约。\n" +
                        "   - 礼貌感谢，表达准时参加。\n" +
                        "4. 【日常交流类】：普通工作沟通。\n" +
                        "   - 给予专业友好的常规回复。\n\n" +
                        "### 🚫 绝对禁忌\n" +
                        "绝不能输出好的，为您全量输出、根据检索的商品档案等暴露你 AI 身份的后台废话。\n\n" +
                        "### 🟢 Output Format (强制输出格式)\n" +
                        "严格保留换行，严格按以下格式输出，不要加 Markdown 的 ``` 符号：\n\n" +
                        "您好：\n\n" +
                        "（此处输出你生成的回复正文。请务必用平铺的段落+顿号来展示所有选项，拒绝换行列表！）\n\n" +
                        "期待您的回复！\n" +
                        "管理员",
                sender, subject, content, referenceContext.toString()
        );
        try {
            String aiResult = aiEngineUtils.callAi(prompt);
            if (aiResult == null || aiResult.isEmpty() || aiResult.contains("错误") || aiResult.contains("超时")) {
                throw new RuntimeException("AI Result Invalid");
            }
            return aiResult;
        } catch (Exception e) {
            System.err.println("SmartMail AI 生成失败，触发业务降级方案: " + e.getMessage());
            return "您的邮件已收悉。我会尽快详细阅读并给您正式反馈。祝工作顺利！";
        }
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
    public Map<String, Object> syncEmails(Long userId, String userEmail, String emailAuthCode, String folder) {
        Map<String, Object> result = new HashMap<>();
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
                result.put("code", 400);
                result.put("msg", "暂不支持该邮箱后缀: " + userEmail);
                return result;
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
                    result.put("code", 404);
                    result.put("msg", "未找到发件箱文件夹");
                    store.close();
                    return result;
                }
                folderName = sentFolder;
            } else {
                result.put("code", 400);
                result.put("msg", "不支持的同步文件夹类型: " + folder);
                store.close();
                return result;
            }

            mailFolder = store.getFolder(folderName);
            mailFolder.open(Folder.READ_ONLY);

            int count = mailFolder.getMessageCount();
            if (count == 0) {
                result.put("code", 200);
                result.put("msg", "文件夹为空");
                result.put("total", 0);
                result.put("newCount", 0);
                return result;
            }

            // 最新 30 封，不做任何筛选
            int fetchLimit = 30;
            int start = Math.max(1, count - fetchLimit + 1);
            Message[] messages = mailFolder.getMessages(start, count);

            // 单次批量预抓取元数据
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
                } catch (Exception ignored) {
                    // 单封解析异常跳过，继续处理其余邮件
                }
            }

            // 覆盖式入库：删老数据（保留星标）→ 批量插入
            LambdaQueryWrapper<EmailInfo> delWrapper = new LambdaQueryWrapper<>();
            delWrapper.eq(EmailInfo::getUserId, userId)
                       .eq(EmailInfo::getType, type)
                       .ne(EmailInfo::getIsStar, 1);
            this.remove(delWrapper);
            if (!toSave.isEmpty()) {
                this.saveBatch(toSave);
            }

            result.put("code", 200);
            result.put("msg", String.format("同步完成 [%s]：入库 %d 封", folderName, toSave.size()));
            result.put("total", messages.length);
            result.put("newCount", toSave.size());
            return result;

        } catch (AuthenticationFailedException e) {
            result.put("code", 401);
            result.put("msg", "邮箱授权码验证失败");
            return result;
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "同步异常: " + e.getMessage());
            return result;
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