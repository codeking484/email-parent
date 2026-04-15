package com.email.system.mapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.email.system.entity.EmailContact;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface EmailContactMapper extends BaseMapper<EmailContact> {}