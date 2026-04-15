package com.email.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.email.system.entity.EmailInfo;

import org.apache.ibatis.annotations.Mapper;

/**
 * 邮件信息Mapper接口
 */
@Mapper
public interface EmailInfoMapper extends BaseMapper<EmailInfo> {
}
