package com.email.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("email_contact")
public class EmailContact {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String name;
    private String email;
    private String phone;
    private String remark;
    private Integer isStar; // 0-未标星, 1-已标星
    private LocalDateTime createTime;
}