package com.yang.code.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 单聊规则实体（未互关限制/回复解锁）。
 */
@Data
@TableName("single_chat_rule")
public class SingleChatRule implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 较小用户ID */
    private Long userA;

    /** 较大用户ID */
    private Long userB;

    /** 0=normal,1=limited,2=blocked */
    private Integer state;

    private Long firstSenderId;

    private Long firstMessageId;

    /** 0/1 */
    private Integer unlockedByReply;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
