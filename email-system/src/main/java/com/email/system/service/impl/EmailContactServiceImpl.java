package com.email.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.email.system.entity.EmailContact;
import com.email.system.mapper.EmailContactMapper;
import com.email.system.service.EmailContactService;
import org.springframework.stereotype.Service;


@Service
public class EmailContactServiceImpl
        extends ServiceImpl<EmailContactMapper, EmailContact>
        implements EmailContactService {

}