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
            // 【关键修改】：将 Top-K 检索量从 3 放大到 10，防止多表查询时数据被截断挤出！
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
        // ==========================================

        // 【关键修改：X 光日志透视】打印大模型实际接收到的知识库内容
        System.out.println("================= 大模型即将阅读的知识库 =================");
        System.out.println(referenceContext.toString());
        System.out.println("========================================================");

        // 构建精细化提示词 (黄金数据适配版：修复了转义符 Bug)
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
                        "   - ⚠️ 反截断红线（生死指令）：当顾客询问“有哪些选项”时，不管知识库里有多少个，你必须将它们【一个不漏地全量输出】！绝不能使用“等”、“以此类推”进行省略。\n" +
                        "   - 💎 专业属性应用：现在的档案数据非常规范，包含标准的“中文名称”（如：藏青色、100%%纯棉）以及“特性说明/参数”。回复时，请【直接使用中文名称】，不要向外输出内部代码（如 BLK、COT）。若顾客询问特定需求（如“透气”、“身高175穿什么”），你必须聪明地结合档案中的特性说明和参数进行专业解答与推荐。\n" +
                        "   - 💡 强制排版策略：绝对禁止使用垂直的换行列表！列举大量选项（如颜色）时，必须把所有选项用【顿号（、）】连接起来，写成完整的一段话。\n" +
                        "2. 【接收通知类】：对方下发通知。\n" +
                        "   - 表达“已收到并会跟进”，严禁重复对方原文。\n" +
                        "3. 【邀约请求类】：对方发送会议邀约。\n" +
                        "   - 礼貌感谢，表达准时参加。\n" +
                        "4. 【日常交流类】：普通工作沟通。\n" +
                        "   - 给予专业友好的常规回复。\n\n" +
                        "### 🚫 绝对禁忌\n" +
                        "绝不能输出“好的，为您全量输出”、“根据检索的商品档案”等暴露你 AI 身份的后台废话。\n\n" +
                        "### 🟢 Output Format (强制输出格式)\n" +
                        "严格保留换行，严格按以下格式输出，不要加 Markdown 的 ``` 符号：\n\n" +
                        "您好：\n\n" +
                        "（此处输出你生成的回复正文。请务必用平铺的段落+顿号来展示所有选项，拒绝换行列表！）\n\n" +
                        "期待您的回复！\n" +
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