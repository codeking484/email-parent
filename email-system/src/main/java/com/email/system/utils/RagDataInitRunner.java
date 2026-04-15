package com.email.system.utils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.EmailInfo;
import com.email.system.entity.SysNotice;
import com.email.system.mapper.EmailInfoMapper;
import com.email.system.mapper.SysNoticeMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RagDataInitRunner implements ApplicationRunner {

    @Autowired
    private EmailInfoMapper emailInfoMapper;

    @Autowired
    private SysNoticeMapper sysNoticeMapper; // 【新增】：注入通知Mapper

    @Autowired
    private VectorStoreUtils vectorStoreUtils;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        System.out.println("====== 开始加载 RAG 知识库（历史邮件 + 企业通知） ======");

        // 1. 加载历史已发送邮件 (个人风格数据)
        LambdaQueryWrapper<EmailInfo> emailWrapper = new LambdaQueryWrapper<>();
        emailWrapper.eq(EmailInfo::getType, 1);
        List<EmailInfo> sentEmails = emailInfoMapper.selectList(emailWrapper);
        int emailCount = 0;
        if (sentEmails != null) {
            for (EmailInfo email : sentEmails) {
                if (email.getContent() != null && email.getContent().trim().length() > 10) {
                    String cleanContent = email.getContent().replaceAll("<[^>]+>", "");
                    vectorStoreUtils.addDocument(cleanContent); // 普通邮件直接存
                    emailCount++;
                }
            }
        }

        // 2. 【核心新增】：加载已发布的企业通知 (官方事实数据)
        LambdaQueryWrapper<SysNotice> noticeWrapper = new LambdaQueryWrapper<>();
        noticeWrapper.eq(SysNotice::getIsActive, 1); // 只查已发布的
        List<SysNotice> notices = sysNoticeMapper.selectList(noticeWrapper);
        int noticeCount = 0;
        if (notices != null) {
            for (SysNotice notice : notices) {
                // 必须打上强标签，告诉大模型这是官方事实
                String noticeText = "【企业官方通知】标题：" + notice.getTitle() + "。内容：" + notice.getContent();
                vectorStoreUtils.addDocument(noticeText);
                noticeCount++;
            }
        }

        System.out.println("====== RAG 知识库构建完毕！======");
        System.out.println("成功加载 " + emailCount + " 封历史邮件风格数据");
        System.out.println("成功加载 " + noticeCount + " 条企业官方通知");
    }
}