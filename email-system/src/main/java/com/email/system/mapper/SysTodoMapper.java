package com.email.system.mapper;

import com.email.system.entity.SysTodo;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * @author 18318
 * @description 针对表【sys_todo(系统待办事项表)】的数据库操作Mapper
 * @createDate 2026-03-24 10:00:00
 * @Entity com.email.system.entity.SysTodo1
 */
@Mapper
public interface SysTodoMapper extends BaseMapper<SysTodo> {

}