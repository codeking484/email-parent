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


        // 1. 种子示例通知（首次启动自动创建）
        try {
            seedSampleNotices();
        } catch (Exception e) {
            System.err.println("种子通知加载失败（可能缺少 importance 列，请执行 SQL 迁移）: " + e.getMessage());
        }

        // 2. 加载企业通知
        try {
            loadNotices();
        } catch (Exception e) {
            System.err.println("企业通知加载失败（可能缺少 importance 列）: " + e.getMessage());
        }

        // 3. 加载本地 CSV 商品档案数据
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

    /**
     * 首次启动自动创建示例企业通知（按标题去重，避免重复插入）
     */
    private void seedSampleNotices() {
        Long count = sysNoticeMapper.selectCount(null);
        if (count != null && count >= 5) {
            System.out.println("通知表已有 " + count + " 条数据，跳过种子");
            return;
        }
        System.out.println("--- 种子示例企业通知 ---");
        String[][] samples = {
            {"五一劳动节放假安排通知",
             "根据国家法定节假日规定，5月1日（周四）至5月5日（周一）放假调休，共5天。4月27日（周日）正常上班。\n请各部门提前做好工作安排，放假前关闭电源、门窗，确保安全。预祝大家节日愉快！",
             "1", "1"},
            {"服务器安全维护紧急公告",
             "兹定于2025年5月3日凌晨2:00-6:00进行核心服务器安全补丁升级与数据备份，届时OA系统、邮件系统将暂停服务。\n请各部门提前保存工作文档，避免数据丢失。如有疑问请联系IT运维部。",
             "1", "1"},
            {"消防安全演练通知",
             "公司定于2025年4月28日下午15:00开展全员消防应急疏散演练。届时将拉响消防警报，请全体员工听到警报后沿疏散通道有序撤离至一楼广场集合点。\n请各部门安全员提前确认疏散路线，确保演练安全有序。",
             "1", "1"},
            {"2025年一季度经营分析会议通知",
             "定于2025年4月15日（周二）上午9:00在总部三楼大会议室召开一季度经营分析会。\n会议议题：各部门一季度工作总结、二季度目标计划、重点项目进度汇报。请各部门负责人提前准备汇报材料并准时参加。",
             "1", "0"},
            {"2025年度员工健康体检安排",
             "公司将于2025年5月10日至5月20日组织全体员工年度体检。体检地点为市第一人民医院体检中心，请各部门于4月30日前将参检人员名单报送行政部。\n具体体检时间段将另行通知，请关注后续公告。",
             "1", "0"},
            {"会议室预约制度更新说明",
             "为进一步优化会议室使用效率，即日起会议室预约规则调整如下：\n1. 单次预约时长不超过4小时；2. 提前预约时间由3天延长至7天；3. 预约后15分钟未签到自动释放。\n请登录OA系统查看完整制度文件。",
             "1", "0"},
        };
        int added = 0;
        for (String[] s : samples) {
            SysNotice check = sysNoticeMapper.selectOne(
                new LambdaQueryWrapper<SysNotice>().eq(SysNotice::getTitle, s[0]));
            if (check != null) continue;
            SysNotice notice = new SysNotice();
            notice.setTitle(s[0]);
            notice.setContent(s[1]);
            notice.setIsActive(Integer.valueOf(s[2]));
            notice.setImportance(Integer.valueOf(s[3]));
            notice.setCreateTime(java.time.LocalDateTime.now().minusDays(added + 1));
            sysNoticeMapper.insert(notice);
            added++;
        }
        System.out.println("新增 " + added + " 条示例通知");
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