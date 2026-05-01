package com.email.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("email_info")
public class EmailInfo {
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    private String sender;

    @TableField("receiver")
    private String recipient;

    private String subject;

    private String content;

    private LocalDateTime sendTime;

    /** 邮件状态 */
    private Integer status;

    private String replyContent;

    /** 邮件类型：0-收件, 1-发件 */
    private Integer type;

    private Integer isStar; // 是否标星

    /** 回收站标记 */
    private Integer isDelete;
    /** 邮件唯一标识，用于同步去重 */
    private String messageId;

    @TableField(exist = false)
    private Integer isContact;
}