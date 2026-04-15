package com.email.system.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.email.system.entity.EmailContact;
import com.email.system.mapper.EmailContactMapper;
import com.email.system.service.EmailContactService;
import org.springframework.stereotype.Service;

// 注意：这里的 ServiceImpl 泛型里必须包含 EmailContactMapper
@Service
public class EmailContactServiceImpl
        extends ServiceImpl<EmailContactMapper, EmailContact>
        implements EmailContactService {
    // 只要上面这行写了 EmailContactMapper，MyBatis-Plus 就会自动使用它
}