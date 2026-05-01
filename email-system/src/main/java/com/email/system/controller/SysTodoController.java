package com.email.system.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.email.system.entity.SysTodo;
import com.email.system.service.SysTodoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 待办事项控制器 */
@RestController
@RequestMapping("/api/todo")
@CrossOrigin(origins = "*", maxAge = 3600)
public class SysTodoController {

    @Autowired
    private SysTodoService sysTodoService;

    /** 获取待办列表 */
    @GetMapping("/list")
    public Map<String, Object> getList(@RequestParam String username) {
        Map<String, Object> result = new HashMap<>();

        try {
            LambdaQueryWrapper<SysTodo> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(SysTodo::getUsername, username)
                    .orderByDesc(SysTodo::getCreateTime); // 按创建时间倒序排，新的在前

            List<SysTodo> list = sysTodoService.list(queryWrapper);

            result.put("code", 200);
            result.put("data", list);
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "获取列表失败：" + e.getMessage());
        }

        return result;
    }

    /** 新增待办事项 */
    @PostMapping("/add")
    public Map<String, Object> add(@RequestBody SysTodo sysTodo) {
        Map<String, Object> result = new HashMap<>();

        if (sysTodo.getText() == null || sysTodo.getText().trim().isEmpty()) {
            result.put("code", 400);
            result.put("msg", "待办内容不能为空");
            return result;
        }

        try {
            sysTodo.setDone(0); // 初始未完成
            sysTodo.setCreateTime(LocalDateTime.now());
            sysTodo.setUpdateTime(LocalDateTime.now());

            boolean success = sysTodoService.save(sysTodo);
            if (success) {
                result.put("code", 200);
                result.put("msg", "添加成功");
                result.put("data", sysTodo);
            } else {
                result.put("code", 500);
                result.put("msg", "保存失败");
            }
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "系统异常：" + e.getMessage());
        }

        return result;
    }

    /** 更新待办状态 */
    @PostMapping("/updateStatus")
    public Map<String, Object> updateStatus(@RequestBody SysTodo sysTodo) {
        Map<String, Object> result = new HashMap<>();

        if (sysTodo.getId() == null) {
            result.put("code", 400);
            result.put("msg", "任务ID不能为空");
            return result;
        }

        try {
            sysTodo.setUpdateTime(LocalDateTime.now());
            // 前端传什么字段就更新什么字段
            boolean success = sysTodoService.updateById(sysTodo);

            result.put("code", success ? 200 : 500);
            result.put("msg", success ? "更新成功" : "更新失败");
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "服务器异常");
        }

        return result;
    }

    /** 删除待办事项 */
    @DeleteMapping("/delete/{id}")
    public Map<String, Object> delete(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();

        try {
            boolean success = sysTodoService.removeById(id);
            result.put("code", success ? 200 : 500);
            result.put("msg", success ? "删除成功" : "删除失败");
        } catch (Exception e) {
            result.put("code", 500);
            result.put("msg", "删除异常");
        }

        return result;
    }
}