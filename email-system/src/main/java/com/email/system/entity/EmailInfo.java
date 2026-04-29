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

    /**
     * 数据归属用户ID (实现多租户逻辑隔离的核心思想钢印)
     */
    private Long userId;

    private String sender;

    @TableField("receiver")
    private String recipient;

    private String subject;

    private String content;

    private LocalDateTime sendTime;

    /**
     * 状态：0-未读/未处理, 1-已读/已发送, 2-已回复
     */
    private Integer status;

    private String replyContent;

    /**
     * 邮件类型：0-收到的邮件, 1-发出的邮件
     */
    private Integer type;

    private Integer isStar; // 0-未标星, 1-已标星

    /**
     * 回收站标记：0-正常, 1-已移入回收站
     */
    private Integer isDelete;
    /**
     * 邮件唯一标识 (IMAP Message-ID, 用于同步去重)
     */
    private String messageId;

    @TableField(exist = false)
    private Integer isContact;
}