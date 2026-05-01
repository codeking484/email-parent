package com.email.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.email.system.entity.SysTodo;
import com.email.system.service.SysTodoService;
import com.email.system.mapper.SysTodoMapper;
import org.springframework.stereotype.Service;

/** 待办事项Service实现类 */
@Service
public class SysTodoServiceImpl extends ServiceImpl<SysTodoMapper, SysTodo>
        implements SysTodoService{

}