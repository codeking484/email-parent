package com.email.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@TableName(value ="sys_user")
@Data
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String password;

    private String realName;

    private String phone;

    /**
     * 绑定的发件邮箱地址 (注册必填)
     */
    private String email;

    /**
     * 邮箱授权码 (注册必填)
     */
    private String emailAuthCode;

    /**
     * 个性签名
     */
    private String signature;

    /**
     * 角色：0-普通用户，1-管理员
     */
    private Integer role;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;


}