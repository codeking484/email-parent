package com.email.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.email.system.entity.SysUser;
import com.email.system.service.SysUserService;
import com.email.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;

/** 用户Service实现类 */
@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser>
    implements SysUserService{

}




