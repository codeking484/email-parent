package com.email.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.email.system.entity.SysTodo;
import com.email.system.service.SysTodoService;
import com.email.system.mapper.SysTodoMapper;
import org.springframework.stereotype.Service;

/**
 * @author 18318
 * @description 针对表【sys_todo(系统待办事项表)】的数据库操作Service实现
 * @createDate 2026-03-24 10:00:00
 */
@Service
public class SysTodoServiceImpl extends ServiceImpl<SysTodoMapper, SysTodo>
        implements SysTodoService{

}