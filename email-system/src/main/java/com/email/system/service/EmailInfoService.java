package com.email.system.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.email.system.entity.EmailInfo;

/**
 * 邮件信息Service接口
 */
public interface EmailInfoService extends IService<EmailInfo> {
    /**
     * 分页查询邮件列表
     * @param pageNum 页码
     * @param pageSize 页大小
     * @return 分页结果
     */
    Page<EmailInfo> getEmailList(Integer pageNum, Integer pageSize);
    String generateSmartReply(EmailInfo mail);
}
