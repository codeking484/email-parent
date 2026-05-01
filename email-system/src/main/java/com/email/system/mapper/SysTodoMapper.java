package com.email.system.mapper;

import com.email.system.entity.SysTodo;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 待办事项Mapper接口 */
@Mapper
public interface SysTodoMapper extends BaseMapper<SysTodo> {

}