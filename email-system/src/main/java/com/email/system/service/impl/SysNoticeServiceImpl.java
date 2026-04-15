package com.email.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.email.system.entity.SysNotice;
import com.email.system.mapper.SysNoticeMapper;
import com.email.system.service.SysNoticeService;
import org.springframework.stereotype.Service;

@Service
public class SysNoticeServiceImpl extends ServiceImpl<SysNoticeMapper, SysNotice> implements SysNoticeService {
}