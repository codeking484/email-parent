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

    private String title;      // 通知标题 (如：中秋节放假通知)
    private String content;    // 通知内容 (如：9月15日至17日放假...)

    /**
     * 是否发布：0-草稿, 1-已发布
     */
    private Integer isActive;

    /**
     * 重要程度：0-普通通知, 1-重要通知（置顶标红）
     */
    private Integer importance;

    private LocalDateTime createTime;
}