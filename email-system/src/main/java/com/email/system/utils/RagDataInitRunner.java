package com.email.system.utils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.EmailInfo;
import com.email.system.entity.SysNotice;
import com.email.system.mapper.EmailInfoMapper;
import com.email.system.mapper.SysNoticeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
public class RagDataInitRunner implements ApplicationRunner {

    @Autowired
    private EmailInfoMapper emailInfoMapper;

    @Autowired
    private SysNoticeMapper sysNoticeMapper;

    @Autowired
    private VectorStoreUtils vectorStoreUtils;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        System.out.println("====== 开始加载 RAG 知识库 ======");


        // 1. 加载企业通知
        loadNotices();

        // 2. 加载本地 CSV 商品档案数据
        System.out.println("--- 正在加载商品档案 CSV 数据 ---");
        loadLocalCsv("cloth_category.csv", "服装分类");
        loadLocalCsv("color.csv", "颜色字典");
        loadLocalCsv("fabric_type.csv", "面料类型");
        loadLocalCsv("size.csv", "尺码规格");
        loadLocalCsv("type.csv", "商品大类");

        System.out.println("====== RAG 知识库构建完毕！======");
    }

    private void loadEmails() {
        LambdaQueryWrapper<EmailInfo> emailWrapper = new LambdaQueryWrapper<>();
        emailWrapper.eq(EmailInfo::getType, 1);
        List<EmailInfo> sentEmails = emailInfoMapper.selectList(emailWrapper);
        int count = 0;
        if (sentEmails != null) {
            for (EmailInfo email : sentEmails) {
                if (email.getContent() != null && email.getContent().trim().length() > 10) {
                    vectorStoreUtils.addDocument(email.getContent().replaceAll("<[^>]+>", ""));
                    count++;
                }
            }
        }
        System.out.println("成功加载 " + count + " 封历史邮件风格数据");
    }

    private void loadNotices() {
        LambdaQueryWrapper<SysNotice> noticeWrapper = new LambdaQueryWrapper<>();
        noticeWrapper.eq(SysNotice::getIsActive, 1);
        List<SysNotice> notices = sysNoticeMapper.selectList(noticeWrapper);
        int count = 0;
        if (notices != null) {
            for (SysNotice notice : notices) {
                String noticeText = "【企业官方通知】标题：" + notice.getTitle() + "。内容：" + notice.getContent();
                vectorStoreUtils.addDocument(noticeText);
                count++;
            }
        }
        System.out.println("成功加载 " + count + " 条企业官方通知");
    }

    /**
     * 解析 CSV 并将整张表“打包”转换为大模型能懂的一长段自然语言
     */
    private void loadLocalCsv(String fileName, String description) {
        try {
            ClassPathResource resource = new ClassPathResource("csv/" + fileName);
            if (!resource.exists()) {
                System.out.println("⚠️ 未找到文件: " + fileName);
                return;
            }
            // 假设 CSV 是 UTF-8 编码
            BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8));
            String headerLine = reader.readLine();
            if (headerLine == null) return;

            // 处理表头，去掉可能存在的双引号
            String[] headers = headerLine.replace("\"", "").split(",");

            // 【核心修改】：不再逐行存入，而是准备一个巨大的 StringBuilder 把整张表吃进去
            StringBuilder tableSummary = new StringBuilder("【商品档案数据】以下是当前系统支持的全部完整的 " + description + " 列表，包含所有可用选项：\n");

            String line;
            int count = 0;
            while ((line = reader.readLine()) != null) {
                // 如果 CSV 包含逗号等特殊字符，简单的 split 可能会有问题，但对于基础的字典表足够了
                String[] values = line.replace("\"", "").split(",");

                tableSummary.append("- 第").append(count + 1).append("项：");
                for (int i = 0; i < headers.length && i < values.length; i++) {
                    tableSummary.append(headers[i]).append("为[").append(values[i]).append("]；");
                }
                tableSummary.append("\n");
                count++;
            }

            // 【关键】：把拼接好的这“一整张表”作为一个完整的超大文档，一次性存入内存知识库！
            vectorStoreUtils.addDocument(tableSummary.toString());
            System.out.println("成功将 " + count + " 条 [" + description + "] 数据打包成 1 条完整档案存入知识库");

            reader.close();
        } catch (Exception e) {
            System.err.println("解析CSV失败: " + fileName + "，原因：" + e.getMessage());
        }
    }
}