package com.email.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.EmailContact;
import com.email.system.entity.SysUser;
import com.email.system.service.EmailContactService;
import com.email.system.service.SysUserService;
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

    @Autowired
    private SysUserService sysUserService;

    /**
     * 1. 获取当前用户的联系人 (支持搜索姓名或邮箱)
     */
    @GetMapping("/list")
    public Map<String, Object> list(@RequestParam(required = false) String keyword,
                                    @RequestParam String currentUsername) {
        Map<String, Object> res = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                res.put("code", 401);
                res.put("msg", "识别用户失败");
                return res;
            }

            LambdaQueryWrapper<EmailContact> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(EmailContact::getUserId, user.getId());
            // 如果有关键字，匹配姓名或邮箱
            if (keyword != null && !keyword.isEmpty()) {
                wrapper.and(w -> w.like(EmailContact::getName, keyword)
                        .or()
                        .like(EmailContact::getEmail, keyword));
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
     * 2. 新增联系人（绑定当前用户）
     */
    @PostMapping("/add")
    public Map<String, Object> add(@RequestBody EmailContact contact,
                                   @RequestParam String currentUsername) {
        Map<String, Object> res = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                res.put("code", 401);
                res.put("msg", "识别用户失败");
                return res;
            }
            contact.setUserId(user.getId());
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
     * 3. 修改联系人信息（仅允许修改自己的）
     */
    @PutMapping("/update")
    public Map<String, Object> update(@RequestBody EmailContact contact,
                                      @RequestParam String currentUsername) {
        Map<String, Object> res = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                res.put("code", 401);
                res.put("msg", "识别用户失败");
                return res;
            }
            // 仅允许修改当前用户自己的联系人
            LambdaQueryWrapper<EmailContact> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(EmailContact::getId, contact.getId())
                    .eq(EmailContact::getUserId, user.getId());
            boolean success = contactService.update(contact, wrapper);
            res.put("code", success ? 200 : 500);
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "更新失败：" + e.getMessage());
        }
        return res;
    }

    /**
     * 4. 删除联系人（仅允许删除自己的）
     */
    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable Long id,
                                      @RequestParam String currentUsername) {
        Map<String, Object> res = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                res.put("code", 401);
                res.put("msg", "识别用户失败");
                return res;
            }
            // 仅允许删除当前用户自己的联系人
            LambdaQueryWrapper<EmailContact> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(EmailContact::getId, id)
                    .eq(EmailContact::getUserId, user.getId());
            boolean success = contactService.remove(wrapper);
            res.put("code", success ? 200 : 500);
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "删除失败：" + e.getMessage());
        }
        return res;
    }

    /**
     * 5. 获取联系人详情（仅允许查看自己的）
     */
    @GetMapping("/{id}")
    public Map<String, Object> getInfo(@PathVariable Long id,
                                       @RequestParam String currentUsername) {
        Map<String, Object> res = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                res.put("code", 401);
                res.put("msg", "识别用户失败");
                return res;
            }
            LambdaQueryWrapper<EmailContact> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(EmailContact::getId, id)
                    .eq(EmailContact::getUserId, user.getId());
            res.put("code", 200);
            res.put("data", contactService.getOne(wrapper));
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "查询失败：" + e.getMessage());
        }
        return res;
    }

    /**
     * 6. 切换联系人星标状态
     */
    @PostMapping("/star/{id}")
    public Map<String, Object> toggleStar(@PathVariable Long id,
                                          @RequestParam String currentUsername) {
        Map<String, Object> res = new HashMap<>();
        try {
            SysUser user = sysUserService.getOne(
                    new LambdaQueryWrapper<SysUser>().eq(SysUser::getUsername, currentUsername));
            if (user == null) {
                res.put("code", 401);
                res.put("msg", "识别用户失败");
                return res;
            }
            LambdaQueryWrapper<EmailContact> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(EmailContact::getId, id)
                    .eq(EmailContact::getUserId, user.getId());
            EmailContact contact = contactService.getOne(wrapper);
            if (contact == null) {
                res.put("code", 404);
                res.put("msg", "联系人不存在");
                return res;
            }
            contact.setIsStar(contact.getIsStar() == null || contact.getIsStar() == 0 ? 1 : 0);
            boolean success = contactService.updateById(contact);
            res.put("code", success ? 200 : 500);
            res.put("data", contact.getIsStar());
        } catch (Exception e) {
            res.put("code", 500);
            res.put("msg", "操作失败：" + e.getMessage());
        }
        return res;
    }
}
