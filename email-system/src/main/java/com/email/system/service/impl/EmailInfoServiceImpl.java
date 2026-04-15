package com.email.system.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.email.system.entity.EmailInfo;
import com.email.system.mapper.EmailInfoMapper;
import com.email.system.service.EmailInfoService;
import com.email.system.utils.AiEngineUtils;
import com.email.system.utils.VectorStoreUtils;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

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
        // 增加对换行符和特殊字符的初步处理，防止干扰 Prompt 结构
        String sender = (mail.getSender() != null) ? mail.getSender() : "未知发件人";
        String subject = (mail.getSubject() != null) ? mail.getSubject() : "无主题";
        String content = (mail.getContent() != null) ? mail.getContent().replaceAll("\\s+", " ") : "无正文内容";

        // ==========================================
        // 2. 【核心新增：RAG 检索增强段落】
        // ==========================================
        StringBuilder referenceContext = new StringBuilder();
        try {
            // 拿着新收到的邮件正文，去内存向量库里找 3 篇最相似的“已发送”历史回信
            List<EmbeddingMatch<TextSegment>> relevantMails = vectorStoreUtils.searchSimilar(content, 3);

            if (relevantMails != null && !relevantMails.isEmpty()) {
                for (int i = 0; i < relevantMails.size(); i++) {
                    referenceContext.append(i + 1).append(". ")
                            .append(relevantMails.get(i).embedded().text())
                            .append("\n");
                }
            } else {
                referenceContext.append("暂无历史风格参考，请按标准商务语气回复。");
            }
        } catch (Exception e) {
            // 容错处理：如果知识库挂了，不影响基础的 AI 回复功能
            System.err.println("RAG 检索失败，退回基础生成模式: " + e.getMessage());
            referenceContext.append("暂无历史风格参考，请按标准商务语气回复。");
        }
        // ==========================================

        // 构建精细化提示词 (注入了双重 RAG 上下文 + 意图分类路由 + 强力防幻觉机制)
        String prompt = String.format(
                "### Role\n你是一位极其严谨的专业企业行政助理。\n\n" +
                        "### Context\n我们需要回复以下这封新收到的邮件。\n" +
                        "- 发件人: %s\n" +
                        "- 邮件主题: %s\n" +
                        "- 原始正文: %s\n\n" +
                        "### Knowledge Base (检索到的相关内部资料)\n" +
                        "【注意】：以下是系统提供的唯一事实依据。如果为空或者与问题无关，说明系统目前没有任何相关信息！\n" +
                        "[%s]\n\n" +
                        "### 🔴 Rules (意图识别与【最高事实铁律】)\n" +
                        "在拟稿前，判断对方邮件的意图，并像机器一样严格执行以下策略，绝不可擅自发挥：\n" +
                        "1. 【业务询问类】：对方询问具体事务（如体检、放假、政策、开会等）。\n" +
                        "   - ⚠️ 事实检验：你必须且只能从【Knowledge Base】中寻找答案。\n" +
                        "   - 🛑 防幻觉红线：如果【Knowledge Base】中没有明确包含对方询问的这件事情，你**严禁依靠自己的常识去编造任何时间、地点、机构名单或安排**！只要查不到，你就必须一字不差地回复兜底话术：“您好，目前暂未收到关于此事的最新官方通知，请留意后续具体消息。”\n" +
                        "2. 【接收通知类】：对方下发通知或同步信息。\n" +
                        "   - 用一段完整、得体的商务话术表达“已收到并会跟进”。\n" +
                        "   - 严禁重复对方的通知原文，严禁只回复“收到”两个字。\n" +
                        "3. 【邀约请求类】：对方发送会议、活动等邀约。\n" +
                        "   - 礼貌感谢邀请，并明确表达将准时参加。\n" +
                        "4. 【日常交流类】：普通工作沟通。\n" +
                        "   - 结合语境，给予专业友好的常规回复。\n\n" +
                        "### 🚫 绝对禁忌\n" +
                        "绝不能输出“好的，这是生成的回复”、“根据意图识别”、“知识库中没有”等任何暴露你是AI的后台思考过程的文字。\n\n" +
                        "### 🟢 Output Format (强制输出格式)\n" +
                        "严格保留换行，严格按以下格式输出，不要加 Markdown 的 ``` 符号：\n\n" +
                        "您好：\n\n" +
                        "（此处输出你生成的回复正文）\n\n" +
                        "祝工作顺利！\n" +
                        "管理员",
                sender, subject, content, referenceContext.toString()
        );
        try {
            // 4. 调用 AI 工具类获取生成结果
            String aiResult = aiEngineUtils.callAi(prompt);

            // 检查 AI 返回是否包含错误信息
            if (aiResult == null || aiResult.isEmpty() || aiResult.contains("错误") || aiResult.contains("超时")) {
                throw new RuntimeException("AI Result Invalid");
            }

            return aiResult;
        } catch (Exception e) {
            // 降级处理逻辑：在分布式或高并发场景下，确保系统可用性
            System.err.println("SmartMail AI 生成失败，触发业务降级方案: " + e.getMessage());
            return "您的邮件已收悉。我会尽快详细阅读并给您正式反馈。祝工作顺利！";
        }
    }
}