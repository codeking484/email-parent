package com.email.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.SysNotice;
import com.email.system.service.SysNoticeService;
import com.email.system.utils.VectorStoreUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notice")
@CrossOrigin(origins = "*")
public class SysNoticeController {

    @Autowired
    private SysNoticeService sysNoticeService;

    // 注入 RAG 向量知识库工具，用于热更新大模型大脑
    @Autowired
    private VectorStoreUtils vectorStoreUtils;

    /**
     * 获取通知列表
     */
    @GetMapping("/list")
    public Map<String, Object> getNoticeList() {
        Map<String, Object> res = new HashMap<>();
        try {
            LambdaQueryWrapper<SysNotice> wrapper = new LambdaQueryWrapper<>();
            wrapper.orderByDesc(SysNotice::getImportance)
                   .orderByDesc(SysNotice::getCreateTime);
            List<SysNotice> list = sysNoticeService.list(wrapper);
            res.put("code", 200);
            res.put("data", list);
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "查询失败");
        }
        return res;
    }

    /**
     * 新增或编辑通知
     */
    @PostMapping("/save")
    public Map<String, Object> saveNotice(@RequestBody SysNotice notice) {
        Map<String, Object> res = new HashMap<>();
        try {
            if (notice.getId() == null) {
                notice.setCreateTime(LocalDateTime.now());
            } else {
                // 编辑时，更新时间等操作可以在这里加
            }
            sysNoticeService.saveOrUpdate(notice);

            // 如果通知状态为已发布 (1)，立刻同步进 AI 知识库
            if (notice.getIsActive() != null && notice.getIsActive() == 1) {
                String noticeText = "【企业官方通知】标题：" + notice.getTitle() + "。内容：" + notice.getContent();
                vectorStoreUtils.addDocument(noticeText);
                System.out.println("AI知识库热更新完成: " + notice.getTitle());
            }

            res.put("code", 200);
            res.put("msg", "保存成功");
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "保存失败：" + e.getMessage());
        }
        return res;
    }

    /**
     * 删除通知
     */
    @DeleteMapping("/delete/{id}")
    public Map<String, Object> deleteNotice(@PathVariable Long id) {
        Map<String, Object> res = new HashMap<>();
        boolean success = sysNoticeService.removeById(id);
        res.put("code", success ? 200 : 500);
        res.put("msg", success ? "删除成功" : "删除失败");
        return res;
    }
}