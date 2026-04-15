package com.email.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.EmailContact;
import com.email.system.service.EmailContactService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/email/contact")
@CrossOrigin(origins = "*")
public class EmailContactController {

    @Autowired
    private EmailContactService contactService;

    /**
     * 1. 获取所有联系人 (支持搜索姓名或邮箱)
     */
    @GetMapping("/list")
    public Map<String, Object> list(@RequestParam(required = false) String keyword) {
        Map<String, Object> res = new HashMap<>();
        try {
            LambdaQueryWrapper<EmailContact> wrapper = new LambdaQueryWrapper<>();
            // 如果有关键字，匹配姓名或邮箱
            if (keyword != null && !keyword.isEmpty()) {
                wrapper.like(EmailContact::getName, keyword)
                        .or()
                        .like(EmailContact::getEmail, keyword);
            }
            wrapper.orderByAsc(EmailContact::getName);

            List<EmailContact> list = contactService.list(wrapper);
            res.put("code", 200);
            res.put("data", list);
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "获取失败：" + e.getMessage());
        }
        return res;
    }

    /**
     * 2. 新增联系人
     */
    @PostMapping("/add")
    public Map<String, Object> add(@RequestBody EmailContact contact) {
        Map<String, Object> res = new HashMap<>();
        try {
            contact.setCreateTime(LocalDateTime.now());
            boolean success = contactService.save(contact);
            res.put("code", success ? 200 : 500);
            res.put("msg", success ? "保存成功" : "保存失败");
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "服务端异常");
        }
        return res;
    }

    /**
     * 3. 修改联系人信息
     */
    @PutMapping("/update")
    public Map<String, Object> update(@RequestBody EmailContact contact) {
        Map<String, Object> res = new HashMap<>();
        boolean success = contactService.updateById(contact);
        res.put("code", success ? 200 : 500);
        return res;
    }

    /**
     * 4. 删除联系人
     */
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        Map<String, Object> res = new HashMap<>();
        boolean success = contactService.removeById(id);
        res.put("code", success ? 200 : 500);
        return res;
    }

    /**
     * 5. 获取联系人详情 (可选)
     */
    @GetMapping("/{id}")
    public Map<String, Object> getInfo(@PathVariable Long id) {
        Map<String, Object> res = new HashMap<>();
        res.put("code", 200);
        res.put("data", contactService.getById(id));
        return res;
    }
}