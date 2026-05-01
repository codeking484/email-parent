package com.email.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("sys_notice")
public class SysNotice {
    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;      // 通知标题
    private String content;    // 通知内容

    /** 发布状态：0-草稿, 1-已发布 */
    private Integer isActive;

    /** 重要程度：0-普通, 1-重要 */
    private Integer importance;

    private LocalDateTime createTime;
}